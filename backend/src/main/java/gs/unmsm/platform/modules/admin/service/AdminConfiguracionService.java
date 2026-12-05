package gs.unmsm.platform.modules.admin.service;

import gs.unmsm.platform.modules.admin.dto.ActualizarConfiguracionRequest;
import gs.unmsm.platform.modules.admin.dto.ConfiguracionSistemaResponse;
import gs.unmsm.platform.modules.admin.model.ConfiguracionSistema;
import gs.unmsm.platform.modules.admin.repository.ConfiguracionSistemaRepository;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Map;
import java.util.stream.Collectors;

@Slf4j
@Service
public class AdminConfiguracionService {

    public static final String CLAVE_SLA_ALERTAS = "sla.alertas.habilitado";
    public static final String CLAVE_SLA_UMBRAL_HORAS = "sla.alertas.umbral_horas";
    public static final String CLAVE_SLA_CONSOLIDADO = "sla.consolidado.habilitado";
    public static final String CLAVE_CORREO_NOTIFICACIONES = "correo.notificaciones.habilitado";

    private final ConfiguracionSistemaRepository configuraciones;
    private final boolean defaultSlaAlertas;
    private final int defaultSlaUmbralHoras;

    public AdminConfiguracionService(
            ConfiguracionSistemaRepository configuraciones,
            @Value("${app.sla.alertas.habilitado:true}") boolean defaultSlaAlertas,
            @Value("${app.sla.alertas.umbral-horas:24}") int defaultSlaUmbralHoras) {
        this.configuraciones = configuraciones;
        this.defaultSlaAlertas = defaultSlaAlertas;
        this.defaultSlaUmbralHoras = Math.max(1, defaultSlaUmbralHoras);
    }

    @Transactional(readOnly = true)
    public ConfiguracionSistemaResponse obtener() {
        Map<String, String> valores = configuraciones.findAll().stream()
                .collect(Collectors.toMap(ConfiguracionSistema::getClave, ConfiguracionSistema::getValor));

        return new ConfiguracionSistemaResponse(
                leerBoolean(valores, CLAVE_SLA_ALERTAS, defaultSlaAlertas),
                leerInt(valores, CLAVE_SLA_UMBRAL_HORAS, defaultSlaUmbralHoras),
                leerBoolean(valores, CLAVE_SLA_CONSOLIDADO, true),
                leerBoolean(valores, CLAVE_CORREO_NOTIFICACIONES, true));
    }

    @Transactional
    public ConfiguracionSistemaResponse actualizar(ActualizarConfiguracionRequest request) {
        guardar(CLAVE_SLA_ALERTAS, String.valueOf(request.slaAlertasHabilitado()),
                "Habilita o deshabilita las alertas automáticas de vencimiento de SLA.");
        guardar(CLAVE_SLA_UMBRAL_HORAS, String.valueOf(request.slaUmbralHoras()),
                "Horas antes del vencimiento para marcar una solicitud en riesgo.");
        guardar(CLAVE_SLA_CONSOLIDADO, String.valueOf(request.slaConsolidadoHabilitado()),
                "Habilita o deshabilita el resumen consolidado diario para supervisores.");
        guardar(CLAVE_CORREO_NOTIFICACIONES, String.valueOf(request.correoNotificacionesHabilitado()),
                "Habilita o deshabilita el envío de notificaciones por correo (SMTP).");

        log.info("Configuración del sistema actualizada: slaAlertas={} umbralHoras={} consolidado={} correo={}",
                request.slaAlertasHabilitado(), request.slaUmbralHoras(),
                request.slaConsolidadoHabilitado(), request.correoNotificacionesHabilitado());

        return new ConfiguracionSistemaResponse(
                request.slaAlertasHabilitado(),
                request.slaUmbralHoras(),
                request.slaConsolidadoHabilitado(),
                request.correoNotificacionesHabilitado());
    }

    private void guardar(String clave, String valor, String descripcion) {
        ConfiguracionSistema entidad = configuraciones.findById(clave)
                .orElseGet(() -> ConfiguracionSistema.builder().clave(clave).build());
        entidad.setValor(valor);
        entidad.setDescripcion(descripcion);
        configuraciones.save(entidad);
    }

    private static boolean leerBoolean(Map<String, String> valores, String clave, boolean defecto) {
        String raw = valores.get(clave);
        return raw == null ? defecto : Boolean.parseBoolean(raw);
    }

    private static int leerInt(Map<String, String> valores, String clave, int defecto) {
        String raw = valores.get(clave);
        if (raw == null) {
            return defecto;
        }
        try {
            int parsed = Integer.parseInt(raw.trim());
            return parsed >= 1 && parsed <= 168 ? parsed : defecto;
        } catch (NumberFormatException ex) {
            return defecto;
        }
    }
}