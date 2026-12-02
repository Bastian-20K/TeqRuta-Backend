package cl.teqruta.backend.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.Table;

@Entity
@Table(name = "boletas")
public class Boleta {
    @Id
    @Column(name = "viaje_id", length = 36)
    private String viajeId;

    @Lob
    @Column(nullable = false, columnDefinition = "MEDIUMBLOB")
    private byte[] imagen;

    @Column(nullable = false, length = 10)
    private String tipoMime;

    @Column(nullable = false)
    private int tamano;

    @Column(nullable = false)
    private long revisionLocal;

    @Column(nullable = false)
    private long modificadoUtc;

    protected Boleta() {}

    public Boleta(String viajeId) {
        this.viajeId = viajeId;
    }

    public void aplicar(byte[] imagen, String tipoMime, long revisionLocal, long modificadoUtc) {
        this.imagen = imagen;
        this.tipoMime = tipoMime;
        this.tamano = imagen.length;
        this.revisionLocal = revisionLocal;
        this.modificadoUtc = modificadoUtc;
    }

    public byte[] getImagen() {
        return imagen;
    }

    public String getTipoMime() {
        return tipoMime;
    }

    public long getRevisionLocal() {
        return revisionLocal;
    }
}
