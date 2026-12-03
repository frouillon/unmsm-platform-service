package gs.unmsm.platform.common.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Cambios de esquema que {@code ddl-auto=update} no aplica sobre columnas existentes
 * (Hibernate no relaja restricciones NOT NULL). Idempotente.
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
@RequiredArgsConstructor
public class AjustesEsquema implements ApplicationRunner {

    private static final int ORDEN_MAX = 999;

    private static final Map<String, String> UBICACION_OPCIONAL = Map.of(
            "pabellon", "varchar(100)",
            "nivel", "varchar(50)",
            "ambiente", "varchar(100)");

    private static final Map<String, Integer> ORDEN_PRIORIDADES_BASE = crearOrdenBase();

    private record EstadoBaseBackfill(String nombreMinusculas, String codigo, boolean esFinal) {}

    private static final List<EstadoBaseBackfill> ESTADOS_BASE = List.of(
            new EstadoBaseBackfill("pendiente", "PENDIENTE", false),
            new EstadoBaseBackfill("en revisión", "EN_REVISION", false),
            new EstadoBaseBackfill("asignado", "ASIGNADO", false),
            new EstadoBaseBackfill("en proceso", "EN_PROCESO", false),
            new EstadoBaseBackfill("resuelto", "RESUELTO", false),
            new EstadoBaseBackfill("cerrado", "CERRADO", true));

    private final JdbcTemplate jdbc;

    private static Map<String, Integer> crearOrdenBase() {
        Map<String, Integer> mapa = new LinkedHashMap<>();
        mapa.put("urgente", 1);
        mapa.put("alta", 2);
        mapa.put("media", 3);
        mapa.put("baja", 4);
        return Map.copyOf(mapa);
    }

    @Override
    public void run(ApplicationArguments args) {
        UBICACION_OPCIONAL.forEach((columna, tipo) -> admitirNulos("solicitud", columna, tipo));
        // El consolidado diario es un aviso general, sin solicitud asociada.
        admitirNulos("notificacion", "solicitud_id", "bigint");
        completarPrioridadesHeredadas();
        completarEstadosHeredados();
    }

    /**
     * Completa de forma idempotente {@code activo} y {@code orden} en filas existentes de {@code prioridad}
     * que quedaron con {@code NULL} tras agregar las columnas por {@code ddl-auto=update}.
     * Nunca sobrescribe valores ya definidos por el administrador.
     */
    public void completarPrioridadesHeredadas() {
        int activadas = jdbc.update("update prioridad set activo = true where activo is null");
        if (activadas > 0) {
            log.info("Backfill de prioridad.activo aplicado en {} filas heredadas.", activadas);
        }

        int ordenadasBase = 0;
        for (Map.Entry<String, Integer> entry : ORDEN_PRIORIDADES_BASE.entrySet()) {
            ordenadasBase += jdbc.update(
                    "update prioridad set orden = ? where orden is null and lower(nombre) = ?",
                    entry.getValue(), entry.getKey());
        }

        List<Long> sinOrden = jdbc.queryForList(
                "select id from prioridad where orden is null order by sla_dias asc, id asc",
                Long.class);
        if (!sinOrden.isEmpty()) {
            Integer maxActual = jdbc.queryForObject("select coalesce(max(orden), 0) from prioridad", Integer.class);
            int siguiente = maxActual == null ? 0 : maxActual;
            for (Long id : sinOrden) {
                siguiente = Math.min(siguiente + 1, ORDEN_MAX);
                jdbc.update("update prioridad set orden = ? where id = ? and orden is null", siguiente, id);
            }
        }
        int totalOrdenadas = ordenadasBase + sinOrden.size();
        if (totalOrdenadas > 0) {
            log.info("Backfill de prioridad.orden aplicado en {} filas heredadas.", totalOrdenadas);
        }
    }

    /**
     * Completa de forma idempotente {@code codigo}, {@code es_sistema}, {@code es_final} y {@code activo}
     * en filas existentes de {@code estado} que quedaron con {@code NULL} tras agregar las columnas
     * por {@code ddl-auto=update}. Nunca sobrescribe {@code descripcion} ni valores distintos de {@code NULL}.
     */
    public void completarEstadosHeredados() {
        int codigosBase = 0;
        int sistemaBase = 0;
        int finalBase = 0;
        int activosBase = 0;

        for (EstadoBaseBackfill base : ESTADOS_BASE) {
            codigosBase += jdbc.update(
                    "update estado set codigo = ? where codigo is null and lower(nombre) = ?",
                    base.codigo(), base.nombreMinusculas());
            sistemaBase += jdbc.update(
                    "update estado set es_sistema = true where es_sistema is null and lower(nombre) = ?",
                    base.nombreMinusculas());
            finalBase += jdbc.update(
                    "update estado set es_final = ? where es_final is null and lower(nombre) = ?",
                    base.esFinal(), base.nombreMinusculas());
            activosBase += jdbc.update(
                    "update estado set activo = true where activo is null and lower(nombre) = ?",
                    base.nombreMinusculas());
        }

        int codigosOtros = jdbc.update("update estado set codigo = concat('ESTADO_', id) where codigo is null");
        int sistemaOtros = jdbc.update("update estado set es_sistema = false where es_sistema is null");
        int finalOtros = jdbc.update("update estado set es_final = false where es_final is null");
        int activosOtros = jdbc.update("update estado set activo = true where activo is null");

        int totalActualizaciones = codigosBase + sistemaBase + finalBase + activosBase
                + codigosOtros + sistemaOtros + finalOtros + activosOtros;
        if (totalActualizaciones > 0) {
            log.info("Backfill de estado aplicado (codigos={}, es_sistema={}, es_final={}, activo={}).",
                    codigosBase + codigosOtros, sistemaBase + sistemaOtros,
                    finalBase + finalOtros, activosBase + activosOtros);
        }
    }

    /** Tabla, columna y tipo son constantes de esta clase; nunca vienen del usuario. */
    private void admitirNulos(String tabla, String columna, String tipo) {
        Integer obligatorias = jdbc.queryForObject("""
                select count(*) from information_schema.columns
                where table_schema = database() and table_name = ?
                  and column_name = ? and is_nullable = 'NO'
                """, Integer.class, tabla, columna);
        if (obligatorias != null && obligatorias > 0) {
            jdbc.execute("alter table " + tabla + " modify " + columna + " " + tipo + " null");
            log.info("Columna {}.{} ahora admite nulos.", tabla, columna);
        }
    }
}
