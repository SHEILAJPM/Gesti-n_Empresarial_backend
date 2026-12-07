package desarrolloWeb.backend.dto;

import desarrolloWeb.backend.entity.Trabajador;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

public record TrabajadorResponse(
        Long id,
        String nombres,
        String documentoIdentidad,
        String cargo,
        String area,
        String estado,
        LocalDate fechaNacimiento,
        String telefono,
        String correo,
        String direccion,
        LocalDate fechaIngreso,
        BigDecimal sueldo,
        String sistemaPension,
        String afp,
        String banco,
        String numeroCuenta,
        LocalDate fechaCese,
        String motivoCese,
        LocalTime horaEntrada,
        LocalTime horaSalida,
        Long sedeId,
        Integer diasPorSemana,
        String tipoDocumento,
        String nacionalidad,
        String regimenLaboral,
        String tipoContrato,
        LocalDate finContrato,
        String categoriaOcupacional,
        String cuspp,
        String tipoComisionAfp,
        boolean eps,
        boolean sctr,
        String modalidad,
        boolean discapacidad,
        String tipoCuenta) {

    public static TrabajadorResponse de(Trabajador t) {
        return new TrabajadorResponse(t.getId(), t.getNombres(), t.getDocumentoIdentidad(), t.getCargo(), t.getArea(),
                t.getEstado(), t.getFechaNacimiento(), t.getTelefono(), t.getCorreo(), t.getDireccion(),
                t.getFechaIngreso(), t.getSueldo(), t.getSistemaPension(), t.getAfp(), t.getBanco(),
                t.getNumeroCuenta(), t.getFechaCese(), t.getMotivoCese(), t.getHoraEntrada(), t.getHoraSalida(),
                t.getSedeId(), t.getDiasPorSemana(), t.getTipoDocumento(), t.getNacionalidad(), t.getRegimenLaboral(),
                t.getTipoContrato(), t.getFinContrato(), t.getCategoriaOcupacional(), t.getCuspp(),
                t.getTipoComisionAfp(), t.isEps(), t.isSctr(), t.getModalidad(), t.isDiscapacidad(), t.getTipoCuenta());
    }
}
