package cl.teqruta.backend.service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Locale;
import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;

import cl.teqruta.backend.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.web.multipart.MultipartFile;

record ImagenBoleta(byte[] bytes, String tipoMime) {
    static final int MAX_BYTES = 2 * 1024 * 1024;
    private static final int MAX_LADO = 4096;
    private static final long MAX_PIXELES = 8_000_000;
    private static final byte[] FIN_PNG = HexFormat.of().parseHex("0000000049454e44ae426082");

    static ImagenBoleta leer(MultipartFile archivo) {
        if (archivo.isEmpty()) {
            throw invalida();
        }
        if (archivo.getSize() > MAX_BYTES) {
            throw new ApiException(HttpStatus.valueOf(413), "La fotografía supera 2 MiB");
        }

        try {
            byte[] bytes = archivo.getBytes();
            try (var entrada = new MemoryCacheImageInputStream(new ByteArrayInputStream(bytes))) {
                var lectores = ImageIO.getImageReaders(entrada);
                if (!lectores.hasNext()) {
                    throw invalida();
                }
                var lector = lectores.next();
                try {
                    String tipoMime = switch (lector.getFormatName().toLowerCase(Locale.ROOT)) {
                        case "jpeg" -> "image/jpeg";
                        case "png" -> "image/png";
                        default -> throw invalida();
                    };
                    // ImageIO puede decodificar los píxeles de un PNG aunque falte su bloque IEND.
                    if ("image/png".equals(tipoMime) && (bytes.length < FIN_PNG.length
                            || !Arrays.equals(bytes, bytes.length - FIN_PNG.length, bytes.length,
                            FIN_PNG, 0, FIN_PNG.length))) {
                        throw invalida();
                    }
                    lector.setInput(entrada, true, true);
                    int ancho = lector.getWidth(0);
                    int alto = lector.getHeight(0);
                    if (ancho < 1 || alto < 1 || ancho > MAX_LADO || alto > MAX_LADO
                            || (long) ancho * alto > MAX_PIXELES) {
                        throw new ApiException(HttpStatus.BAD_REQUEST, "Dimensiones de fotografía inválidas");
                    }
                    lector.addIIOReadWarningListener((origen, aviso) -> {
                        throw invalida();
                    });
                    lector.read(0);
                    return new ImagenBoleta(bytes, tipoMime);
                } finally {
                    lector.dispose();
                }
            }
        } catch (IOException | IllegalArgumentException error) {
            throw invalida();
        }
    }

    private static ApiException invalida() {
        return new ApiException(HttpStatus.BAD_REQUEST, "Se requiere una fotografía JPEG o PNG válida");
    }
}
