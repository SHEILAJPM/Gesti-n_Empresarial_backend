package desarrolloWeb.backend.service;

import desarrolloWeb.backend.dto.ConfiguracionContableDtos.CuentaRequest;
import desarrolloWeb.backend.dto.ConfiguracionContableDtos.CuentaResponse;
import desarrolloWeb.backend.dto.ConfiguracionContableDtos.DiarioRequest;
import desarrolloWeb.backend.dto.ConfiguracionContableDtos.DiarioResponse;
import desarrolloWeb.backend.dto.ConfiguracionContableDtos.ReglaLineaRequest;
import desarrolloWeb.backend.dto.ConfiguracionContableDtos.ReglaLineaResponse;
import desarrolloWeb.backend.dto.ConfiguracionContableDtos.ReglaRequest;
import desarrolloWeb.backend.dto.ConfiguracionContableDtos.ReglaResponse;
import desarrolloWeb.backend.entity.CentroCosto;
import desarrolloWeb.backend.entity.Diario;
import desarrolloWeb.backend.entity.PlanCuenta;
import desarrolloWeb.backend.entity.ReglaContable;
import desarrolloWeb.backend.entity.ReglaContableLinea;
import desarrolloWeb.backend.exception.RecursoNoEncontradoException;
import desarrolloWeb.backend.exception.ReglaNegocioException;
import desarrolloWeb.backend.repository.CentroCostoRepository;
import desarrolloWeb.backend.repository.DiarioRepository;
import desarrolloWeb.backend.repository.PlanCuentaRepository;
import desarrolloWeb.backend.repository.ReglaContableRepository;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;

@Service
public class ConfiguracionContableService {
    private final PlanCuentaRepository cuentaRepository;
    private final DiarioRepository diarioRepository;
    private final ReglaContableRepository reglaRepository;
    private final CentroCostoRepository centroCostoRepository;

    public ConfiguracionContableService(PlanCuentaRepository cuentaRepository, DiarioRepository diarioRepository,
                                       ReglaContableRepository reglaRepository, CentroCostoRepository centroCostoRepository) {
        this.cuentaRepository = cuentaRepository;
        this.diarioRepository = diarioRepository;
        this.reglaRepository = reglaRepository;
        this.centroCostoRepository = centroCostoRepository;
    }

    @Transactional(readOnly = true)
    public List<CuentaResponse> listarCuentas() { return cuentaRepository.findAllByOrderByCodigoAsc().stream().map(this::cuentaResponse).toList(); }

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public CuentaResponse crearCuenta(CuentaRequest request) {
        if (cuentaRepository.existsByCodigo(request.codigo().trim()))
            throw new ReglaNegocioException("Ya existe una cuenta con ese código");
        PlanCuenta cuenta = new PlanCuenta();
        actualizar(cuenta, request);
        return cuentaResponse(cuentaRepository.save(cuenta));
    }

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public CuentaResponse actualizarCuenta(Long id, CuentaRequest request) {
        PlanCuenta cuenta = cuentaRepository.findById(id)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe la cuenta contable"));
        if (!cuenta.getCodigo().equals(request.codigo().trim())
                && cuentaRepository.existsByCodigo(request.codigo().trim()))
            throw new ReglaNegocioException("Ya existe una cuenta con ese código");
        actualizar(cuenta, request);
        return cuentaResponse(cuentaRepository.save(cuenta));
    }

    @Transactional(readOnly = true)
    public List<DiarioResponse> listarDiarios() { return diarioRepository.findAllByOrderByCodigoAsc().stream().map(ConfiguracionContableService::diarioResponse).toList(); }

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public DiarioResponse crearDiario(DiarioRequest request) {
        if (diarioRepository.findByCodigo(request.codigo().trim()).isPresent())
            throw new ReglaNegocioException("Ya existe un diario con ese código");
        Diario diario = new Diario();
        diario.setCodigo(request.codigo().trim());
        diario.setNombre(request.nombre().trim());
        diario.setCodigoSunat(limpiar(request.codigoSunat()));
        return diarioResponse(diarioRepository.save(diario));
    }

    @Transactional(readOnly = true)
    public List<ReglaResponse> listarReglas() { return reglaRepository.listarConDetalle().stream().map(ConfiguracionContableService::reglaResponse).toList(); }

    @Transactional
    @PreAuthorize("hasRole('ADMIN')")
    public ReglaResponse crearRegla(ReglaRequest request) {
        if (reglaRepository.findByCodigo(request.codigo().trim()).isPresent())
            throw new ReglaNegocioException("Ya existe una regla contable con ese código");
        Diario diario = diarioRepository.findById(request.diarioId()).filter(Diario::isActivo)
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe un diario activo"));
        ReglaContable regla = new ReglaContable();
        regla.setCodigo(request.codigo().trim());
        regla.setEventoTipo(request.eventoTipo().trim().toUpperCase());
        regla.setSubtipo(limpiar(request.subtipo()) == null ? null : request.subtipo().trim().toUpperCase());
        regla.setDiario(diario);
        regla.setDescripcion(request.descripcion().trim());
        validarYAgregarLineas(regla, request.lineas());
        return reglaResponse(reglaRepository.save(regla));
    }

    private void actualizar(PlanCuenta cuenta, CuentaRequest request) {
        try {
            cuenta.setTipo(PlanCuenta.TipoCuenta.valueOf(request.tipo().trim().toUpperCase()));
            cuenta.setNaturaleza(PlanCuenta.Naturaleza.valueOf(request.naturaleza().trim().toUpperCase()));
            cuenta.setRubroEeff(PlanCuenta.RubroEeff.valueOf(request.rubroEeff().trim().toUpperCase()));
        } catch (IllegalArgumentException e) {
            throw new ReglaNegocioException("Tipo, naturaleza o rubro de la cuenta no válido");
        }
        cuenta.setCodigo(request.codigo().trim());
        cuenta.setNombre(request.nombre().trim());
        cuenta.setNivel(request.nivel());
        if (request.nivel() < 1 || request.nivel() > 5) throw new ReglaNegocioException("El nivel de cuenta debe estar entre 1 y 5");
        if (request.cuentaPadreId() == null) cuenta.setCuentaPadre(null);
        else cuenta.setCuentaPadre(cuentaRepository.findById(request.cuentaPadreId())
                .orElseThrow(() -> new RecursoNoEncontradoException("No existe la cuenta padre")));
        cuenta.setAceptaMovimiento(request.aceptaMovimiento());
        cuenta.setRequiereCentroCosto(request.requiereCentroCosto());
    }

    private void validarYAgregarLineas(ReglaContable regla, List<ReglaLineaRequest> lineas) {
        List<ReglaLineaRequest> ordenadas = lineas.stream().sorted(Comparator.comparing(ReglaLineaRequest::orden)).toList();
        if (ordenadas.stream().map(ReglaLineaRequest::orden).distinct().count() != ordenadas.size())
            throw new ReglaNegocioException("El orden de las líneas de la regla no puede repetirse");
        for (ReglaLineaRequest request : ordenadas) {
            PlanCuenta cuenta = cuentaRepository.findById(request.cuentaId()).filter(PlanCuenta::isActivo)
                    .filter(PlanCuenta::isAceptaMovimiento)
                    .orElseThrow(() -> new ReglaNegocioException("Una cuenta de la regla no acepta movimientos"));
            CentroCosto cc = request.centroCostoId() == null ? null : centroCostoRepository.findById(request.centroCostoId())
                    .filter(CentroCosto::isActivo).orElseThrow(() -> new RecursoNoEncontradoException("No existe el centro de costo"));
            if (cuenta.isRequiereCentroCosto() && cc == null)
                throw new ReglaNegocioException("La cuenta " + cuenta.getCodigo() + " requiere centro de costo");
            ReglaContableLinea linea = new ReglaContableLinea();
            try {
                linea.setLado(ReglaContableLinea.Lado.valueOf(request.lado().trim().toUpperCase()));
                linea.setFormulaMonto(ReglaContableLinea.FormulaMonto.valueOf(request.formulaMonto().trim().toUpperCase()));
            } catch (IllegalArgumentException e) {
                throw new ReglaNegocioException("Lado o fórmula de monto no válidos");
            }
            linea.setCuenta(cuenta);
            linea.setCentroCosto(cc);
            linea.setGlosaPlantilla(request.glosaPlantilla().trim());
            regla.agregarLinea(linea);
        }
    }

    private static String limpiar(String valor) { return valor == null || valor.isBlank() ? null : valor.trim(); }

    private CuentaResponse cuentaResponse(PlanCuenta c) {
        return new CuentaResponse(c.getId(), c.getCodigo(), c.getNombre(), c.getTipo().name(), c.getNaturaleza().name(),
                c.getNivel(), c.getCuentaPadre() == null ? null : c.getCuentaPadre().getId(), c.isAceptaMovimiento(),
                c.isRequiereCentroCosto(), c.getRubroEeff().name(), c.isActivo());
    }

    private static DiarioResponse diarioResponse(Diario d) {
        return new DiarioResponse(d.getId(), d.getCodigo(), d.getNombre(), d.getCodigoSunat(), d.isActivo());
    }

    private static ReglaResponse reglaResponse(ReglaContable r) {
        return new ReglaResponse(r.getId(), r.getCodigo(), r.getEventoTipo(), r.getSubtipo(), r.getDiario().getCodigo(),
                r.getDescripcion(), r.isActivo(), r.getLineas().stream().map(l -> new ReglaLineaResponse(l.getOrden(),
                        l.getLado().name(), l.getCuenta().getCodigo(), l.getCentroCosto() == null ? null : l.getCentroCosto().getCodigo(),
                        l.getFormulaMonto().name(), l.getGlosaPlantilla())).toList());
    }
}
