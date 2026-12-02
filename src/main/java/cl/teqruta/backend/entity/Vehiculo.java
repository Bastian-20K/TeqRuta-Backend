package cl.teqruta.backend.entity;

public enum Vehiculo {
    Empresa(150), Particular(300);

    private final int tarifa;

    Vehiculo(int tarifa) {
        this.tarifa = tarifa;
    }

    public int tarifa() {
        return tarifa;
    }
}
