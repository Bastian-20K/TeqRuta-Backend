package cl.teqruta.backend.entity;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "viajes")
public class Viaje {
    @Id
    @Column(length = 36)
    private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "usuario_id", nullable = false, updatable = false)
    private Usuario usuario;

    @Column(name = "tecnico", nullable = false, length = 255)
    private String tecnico;

    @Column(name = "matricula", nullable = false, length = 255)
    private String matricula;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "vehiculo", nullable = false, length = 16)
    private Vehiculo vehiculo;

    @Column(name = "origen", nullable = false, length = 255)
    private String origen;

    @Column(name = "destino", nullable = false, length = 255)
    private String destino;

    @Column(name = "odometro_inicio", nullable = false)
    private Integer odometroInicio;

    @Column(name = "inicio_utc", nullable = false)
    private Long inicioUtc;

    @Column(name = "modificado_utc", nullable = false)
    private Long modificadoUtc;

    @Column(name = "odometro_fin")
    private Integer odometroFin;

    @Column(name = "peajes")
    private Integer peajes;

    @Column(name = "fin_utc")
    private Long finUtc;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(name = "estado", nullable = false, length = 16)
    private EstadoViaje estado;

    @Column(name = "revision_local", nullable = false)
    private Long revisionLocal;

    private Integer distancia;

    @Column(name = "costo_provisional")
    private Integer costoProvisional;

    @Version
    @Column(name = "version_servidor", nullable = false)
    private Long versionServidor;

    protected Viaje() {}

    public Viaje(String id, Usuario usuario) {
        this.id = id;
        this.usuario = usuario;
    }

    public void aplicar(String tecnico, String matricula, Vehiculo vehiculo, String origen, String destino, Integer odometroInicio, Long inicioUtc, Long modificadoUtc, Integer odometroFin, Integer peajes, Long finUtc, EstadoViaje estado, Long revisionLocal,
                        Integer distancia, Integer costoProvisional) {
        this.tecnico = tecnico;
        this.matricula = matricula;
        this.vehiculo = vehiculo;
        this.origen = origen;
        this.destino = destino;
        this.odometroInicio = odometroInicio;
        this.inicioUtc = inicioUtc;
        this.modificadoUtc = modificadoUtc;
        this.odometroFin = odometroFin;
        this.peajes = peajes;
        this.finUtc = finUtc;
        this.estado = estado;
        this.revisionLocal = revisionLocal;
        this.distancia = distancia;
        this.costoProvisional = costoProvisional;
    }

    public String getId() { return id; }
    public Long getUsuarioId() { return usuario.getId(); }
    public String getTecnico() { return tecnico; }
    public String getMatricula() { return matricula; }
    public Vehiculo getVehiculo() { return vehiculo; }
    public String getOrigen() { return origen; }
    public String getDestino() { return destino; }
    public Integer getOdometroInicio() { return odometroInicio; }
    public Long getInicioUtc() { return inicioUtc; }
    public Long getModificadoUtc() { return modificadoUtc; }
    public Integer getOdometroFin() { return odometroFin; }
    public Integer getPeajes() { return peajes; }
    public Long getFinUtc() { return finUtc; }
    public EstadoViaje getEstado() { return estado; }
    public Long getRevisionLocal() { return revisionLocal; }
    public Integer getDistancia() { return distancia; }
    public Integer getCostoProvisional() { return costoProvisional; }
    public Long getVersionServidor() { return versionServidor; }
}
