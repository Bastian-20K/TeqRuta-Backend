package cl.teqruta.backend.integration;

import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.Arrays;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import javax.imageio.ImageIO;

import cl.teqruta.backend.entity.Rol;
import cl.teqruta.backend.entity.Usuario;
import cl.teqruta.backend.repository.UsuarioRepository;
import cl.teqruta.backend.repository.ViajeRepository;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ViajesMySqlIT {
    private static final String PASSWORD = "TeqRuta-prueba-local";
    private static final JsonMapper JSON = JsonMapper.builder().build();

    @LocalServerPort
    int puerto;

    @Autowired UsuarioRepository usuarios;
    @Autowired ViajeRepository viajes;
    @Autowired PasswordEncoder bcrypt;

    private final HttpClient cliente = HttpClient.newHttpClient();

    @DynamicPropertySource
    static void mysql(DynamicPropertyRegistry registry) {
        String url = variable("TEQRUTA_TEST_DB_URL");
        if (!url.matches("jdbc:mysql://(?:localhost|127\\.0\\.0\\.1)(?::[0-9]{1,5})?/teqruta_test")) {
            throw new IllegalArgumentException("Usa un servidor local con el esquema desechable teqruta_test");
        }
        registry.add("spring.datasource.url", () -> url);
        registry.add("spring.datasource.username", () -> variable("TEQRUTA_TEST_DB_USERNAME"));
        registry.add("spring.datasource.password", () -> variable("TEQRUTA_TEST_DB_PASSWORD"));
        registry.add("spring.flyway.url", () -> url);
        registry.add("spring.flyway.user", () -> variable("TEQRUTA_TEST_DB_USERNAME"));
        registry.add("spring.flyway.password", () -> variable("TEQRUTA_TEST_DB_PASSWORD"));
        registry.add("teqruta.jwt.secret-base64", () -> Base64.getEncoder().encodeToString(new byte[32]));
    }

    private static String variable(String nombre) {
        String valor = System.getenv(nombre);
        if (valor == null || valor.isBlank()) {
            throw new IllegalStateException("Falta " + nombre);
        }
        return valor;
    }

    @Test
    void autenticaYAplicaPermisosPorRolYPropietario() throws Exception {
        String tecnico = crear(Rol.TECNICO);
        String otro = crear(Rol.TECNICO);
        String admin = crear(Rol.ADMIN);
        String id = UUID.randomUUID().toString();
        String ruta = "/api/viajes/" + id;

        var salud = enviar("GET", "/actuator/health", null, null);
        assertEquals(200, salud.statusCode());
        assertEquals(1, JSON.readTree(salud.body()).size());
        assertEquals(401, enviar("GET", "/api/viajes", null, null).statusCode());
        assertEquals(401, enviar("GET", "/api/viajes", "invalido", null).statusCode());
        assertEquals(401, login(tecnico, "incorrecta").statusCode());
        assertEquals(403, enviar("GET", "/api/viajes", token(admin), null).statusCode());

        String propio = token(tecnico);
        String ajeno = token(otro);
        assertEquals(400, enviar("PUT", "/api/viajes/123", propio, finalizado(1, "A")).statusCode());
        assertEquals(200, enviar("PUT", ruta, propio, finalizado(2, "A")).statusCode());
        assertEquals(200, enviar("GET", ruta, propio, null).statusCode());
        assertEquals(404, enviar("GET", ruta, ajeno, null).statusCode());
        assertEquals(403, enviar("PUT", ruta, ajeno, finalizado(3, "A")).statusCode());
        assertEquals(0, JSON.readTree(enviar("GET", "/api/viajes", ajeno, null).body()).size());
    }

    @Test
    void sincronizaConcurrenciaIdempotenciaYRevisiones() throws Exception {
        String token = token(crear(Rol.TECNICO));
        String id = UUID.randomUUID().toString();
        String ruta = "/api/viajes/" + id;
        String inicial = """
                {"tecnico":"Ana","matricula":"ABCD12","vehiculo":"Empresa","origen":"A","destino":"B",
                 "odometroInicio":100,"inicioUtc":1000,"modificadoUtc":1000,"estado":"EN_CURSO","revisionLocal":1}
                """;
        try (var executor = Executors.newFixedThreadPool(2)) {
            var primero = executor.submit(() -> enviar("PUT", ruta, token, inicial));
            var segundo = executor.submit(() -> enviar("PUT", ruta, token, inicial));
            var a = primero.get(30, TimeUnit.SECONDS);
            var b = segundo.get(30, TimeUnit.SECONDS);
            assertEquals(200, a.statusCode());
            assertEquals(200, b.statusCode());
            assertEquals(JSON.readTree(a.body()), JSON.readTree(b.body()));
        }

        assertEquals(1, JSON.readTree(enviar("GET", "/api/viajes", token, null).body()).size());
        String otroId = "/api/viajes/" + UUID.randomUUID();
        assertEquals(409, enviar("PUT", otroId, token, inicial).statusCode());
        var cierre = enviar("PUT", ruta, token, finalizado(2, "A"));
        assertEquals(200, cierre.statusCode());
        var datos = JSON.readTree(cierre.body());
        assertEquals(id, datos.get("id").asText());
        assertEquals(2, datos.get("revisionLocal").asLong());
        assertEquals(1, datos.get("versionServidor").asLong());
        assertEquals(10, datos.get("distancia").asInt());
        assertEquals(1550, datos.get("costoProvisional").asInt());
        assertEquals(409, enviar("PUT", ruta, token, inicial).statusCode());
        assertEquals(409, enviar("PUT", ruta, token, finalizado(2, "distinto")).statusCode());
        assertEquals(409, enviar("PUT", ruta, token, inicial.replace("\"revisionLocal\":1", "\"revisionLocal\":3")).statusCode());
        assertEquals(200, enviar("PUT", ruta, token, finalizado(3, "editado")).statusCode());
        assertEquals(200, enviar("PUT", otroId, token, inicial).statusCode());
        assertTrue(viajes.existsById(id));
    }

    @Test
    void cargaRecuperaYReemplazaUnaBoletaConRevisionIndependiente() throws Exception {
        String propio = token(crear(Rol.TECNICO));
        String viaje = "/api/viajes/" + UUID.randomUUID();
        String ruta = viaje + "/boleta";
        byte[] png = foto("png", 16, 16);
        byte[] jpeg = foto("jpeg", 16, 16);
        var original = enviar("PUT", viaje, propio, finalizado(12, "A"));
        assertEquals(200, original.statusCode());
        assertEquals(404, enviar("GET", ruta, propio, null).statusCode());

        try (var executor = Executors.newFixedThreadPool(2)) {
            var primero = executor.submit(() -> subir(ruta, propio, "1", png));
            var segundo = executor.submit(() -> subir(ruta, propio, "1", png));
            for (var resultado : List.of(primero, segundo)) {
                var respuesta = resultado.get(30, TimeUnit.SECONDS);
                assertEquals(204, respuesta.statusCode());
                assertEquals("1", respuesta.headers().firstValue("X-Revision-Local").orElseThrow());
                assertEquals(0, respuesta.body().length);
            }
        }
        verificarFoto(ruta, propio, "1", "image/png", png);
        assertEquals(409, subir(ruta, propio, "1", jpeg).statusCode());
        assertEquals(204, subir(ruta, propio, "3", jpeg).statusCode());
        assertEquals(409, subir(ruta, propio, "2", png).statusCode());
        verificarFoto(ruta, propio, "3", "image/jpeg", jpeg);
        assertEquals(JSON.readTree(original.body()), JSON.readTree(enviar("GET", viaje, propio, null).body()));
    }

    @Test
    void rechazaFotosInvalidasYRestringeLaBoletaAlPropietario() throws Exception {
        String propio = token(crear(Rol.TECNICO));
        String ajeno = token(crear(Rol.TECNICO));
        String admin = token(crear(Rol.ADMIN));
        String viaje = "/api/viajes/" + UUID.randomUUID();
        String ruta = viaje + "/boleta";
        assertEquals(200, enviar("PUT", viaje, propio, finalizado(1, "A")).statusCode());
        byte[] png = foto("png", 16, 16);
        assertEquals(400, subir(ruta, propio, "0", png).statusCode());
        assertEquals(400, subir(ruta, propio, "1", new byte[]{1, 2, 3}).statusCode());
        assertEquals(400, subir(ruta, propio, "1", Arrays.copyOf(png, png.length - 1)).statusCode());
        assertEquals(400, subir(ruta, propio, "1", foto("gif", 16, 16)).statusCode());
        assertEquals(400, subir(ruta, propio, "1", foto("png", 4097, 1)).statusCode());
        assertEquals(413, subir(ruta, propio, "1", new byte[2 * 1024 * 1024 + 1]).statusCode());
        assertEquals(404, enviar("GET", ruta, propio, null).statusCode());

        assertEquals(204, subir(ruta, propio, "1", png).statusCode());
        assertEquals(404, subir(ruta, ajeno, "2", png).statusCode());
        assertEquals(404, enviar("GET", ruta, ajeno, null).statusCode());
        assertEquals(403, subir(ruta, admin, "2", png).statusCode());
        assertEquals(403, enviar("GET", ruta, admin, null).statusCode());
        assertEquals(401, subir(ruta, null, "2", png).statusCode());
        assertEquals(401, enviar("GET", ruta, null, null).statusCode());
        verificarFoto(ruta, propio, "1", "image/png", png);
    }

    private static byte[] foto(String formato, int ancho, int alto) throws IOException {
        var salida = new ByteArrayOutputStream();
        assertTrue(ImageIO.write(new BufferedImage(ancho, alto, BufferedImage.TYPE_INT_RGB), formato, salida));
        return salida.toByteArray();
    }

    private HttpResponse<byte[]> subir(String ruta, String token, String revision, byte[] foto) throws Exception {
        String limite = "teqruta-" + UUID.randomUUID();
        var cabecera = HttpRequest.BodyPublishers.ofString(
                "--" + limite + "\r\nContent-Disposition: form-data; name=\"revisionLocal\"\r\n\r\n"
                        + revision + "\r\n--" + limite
                        + "\r\nContent-Disposition: form-data; name=\"foto\"; filename=\"boleta.bin\""
                        + "\r\nContent-Type: application/octet-stream\r\n\r\n");
        var cierre = HttpRequest.BodyPublishers.ofString("\r\n--" + limite + "--\r\n");
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + puerto + ruta))
                .timeout(java.time.Duration.ofSeconds(15))
                .header("Content-Type", "multipart/form-data; boundary=" + limite)
                .PUT(HttpRequest.BodyPublishers.concat(cabecera, HttpRequest.BodyPublishers.ofByteArray(foto), cierre));
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        return cliente.send(request.build(), HttpResponse.BodyHandlers.ofByteArray());
    }

    private void verificarFoto(String ruta, String token, String revision, String mime, byte[] foto) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + puerto + ruta))
                .timeout(java.time.Duration.ofSeconds(15))
                .header("Authorization", "Bearer " + token).GET().build();
        var respuesta = cliente.send(request, HttpResponse.BodyHandlers.ofByteArray());
        assertEquals(200, respuesta.statusCode());
        assertEquals(revision, respuesta.headers().firstValue("X-Revision-Local").orElseThrow());
        assertEquals(mime, respuesta.headers().firstValue("Content-Type").orElseThrow());
        assertEquals(Integer.toString(foto.length), respuesta.headers().firstValue("Content-Length").orElseThrow());
        assertEquals("no-store", respuesta.headers().firstValue("Cache-Control").orElseThrow());
        assertArrayEquals(foto, respuesta.body());
    }

    private String crear(Rol rol) {
        String username = "it-" + UUID.randomUUID();
        usuarios.saveAndFlush(new Usuario(username, bcrypt.encode(PASSWORD), rol));
        return username;
    }

    private String token(String usuario) throws Exception {
        var respuesta = login(usuario, PASSWORD);
        assertEquals(200, respuesta.statusCode());
        return JSON.readTree(respuesta.body()).get("accessToken").asText();
    }

    private HttpResponse<String> login(String usuario, String password) throws Exception {
        return enviar("POST", "/api/auth/login", null,
                "{\"username\":\"%s\",\"password\":\"%s\"}".formatted(usuario, password));
    }

    private HttpResponse<String> enviar(String metodo, String ruta, String token, String json) throws Exception {
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + puerto + ruta))
                .timeout(java.time.Duration.ofSeconds(15))
                .method(metodo, json == null ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(json));
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        if (json != null) {
            request.header("Content-Type", "application/json");
        }
        return cliente.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }

    private String finalizado(long revision, String origen) {
        return """
                {"tecnico":"Ana","matricula":"ABCD12","vehiculo":"Empresa","origen":"%s","destino":"B",
                 "odometroInicio":100,"inicioUtc":1000,"modificadoUtc":2000,"odometroFin":110,
                 "peajes":50,"finUtc":2000,"estado":"FINALIZADO","revisionLocal":%d}
                """.formatted(origen, revision);
    }
}
