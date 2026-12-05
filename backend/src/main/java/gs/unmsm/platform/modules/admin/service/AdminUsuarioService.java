package gs.unmsm.platform.modules.admin.service;

import gs.unmsm.platform.common.exception.BusinessRuleException;
import gs.unmsm.platform.common.exception.FieldValidationException;
import gs.unmsm.platform.common.exception.ResourceNotFoundException;
import gs.unmsm.platform.common.security.UsuarioAutenticado;
import gs.unmsm.platform.modules.admin.dto.CambiarEstadoUsuarioRequest;
import gs.unmsm.platform.modules.admin.dto.GuardarUsuarioRequest;
import gs.unmsm.platform.modules.admin.dto.RolAdminResponse;
import gs.unmsm.platform.modules.admin.dto.UsuarioAdminResponse;
import gs.unmsm.platform.modules.usuario.model.Area;
import gs.unmsm.platform.modules.usuario.model.Rol;
import gs.unmsm.platform.modules.usuario.model.RolNombre;
import gs.unmsm.platform.modules.usuario.model.Usuario;
import gs.unmsm.platform.modules.usuario.repository.AreaRepository;
import gs.unmsm.platform.modules.usuario.repository.RolRepository;
import gs.unmsm.platform.modules.usuario.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.text.Collator;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

@Slf4j
@Service
@RequiredArgsConstructor
public class AdminUsuarioService {

    private static final Locale LOCALE_PE = Locale.forLanguageTag("es-PE");
    private static final int MIN_PASSWORD = 6;

    private final UsuarioRepository usuarios;
    private final RolRepository roles;
    private final AreaRepository areas;
    private final PasswordEncoder passwordEncoder;

    @Transactional(readOnly = true)
    public List<UsuarioAdminResponse> listar(Long rolId, Long areaId, Boolean activo) {
        Collator collator = Collator.getInstance(LOCALE_PE);
        collator.setStrength(Collator.PRIMARY);

        return usuarios.buscarAdmin(rolId, areaId, activo).stream()
                .sorted((a, b) -> collator.compare(a.getNombres(), b.getNombres()))
                .map(UsuarioAdminResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public UsuarioAdminResponse obtener(Long id) {
        return UsuarioAdminResponse.from(buscar(id));
    }

    @Transactional(readOnly = true)
    public List<RolAdminResponse> listarRoles() {
        Map<Long, Long> conteos = mapearConteos(usuarios.contarPorRol());
        return roles.findAll().stream()
                .sorted(Comparator.comparing(Rol::getId))
                .map(rol -> RolAdminResponse.from(rol, conteos.getOrDefault(rol.getId(), 0L)))
                .toList();
    }

    @Transactional
    public UsuarioAdminResponse crear(GuardarUsuarioRequest request) {
        validarPassword(request.password(), true);

        if (usuarios.existsByCorreoInstitucionalIgnoreCase(request.correo())) {
            throw correoDuplicado(request.correo());
        }

        Rol rol = buscarRol(request.rolId());
        Area area = resolverArea(rol, request.areaId());

        Usuario nuevo = Usuario.builder()
                .nombres(request.nombres())
                .correoInstitucional(request.correo())
                .passwordHash(passwordEncoder.encode(request.password()))
                .rol(rol)
                .area(area)
                .activo(request.activo() == null ? Boolean.TRUE : request.activo())
                .build();

        try {
            Usuario guardado = usuarios.saveAndFlush(nuevo);
            log.info("Usuario administrativo creado id={} rol={} activo={}",
                    guardado.getId(), rol.getNombre(), guardado.getActivo());
            return UsuarioAdminResponse.from(guardado);
        } catch (DataIntegrityViolationException ex) {
            throw correoDuplicado(request.correo());
        }
    }

    @Transactional
    public UsuarioAdminResponse actualizar(Long id, GuardarUsuarioRequest request, UsuarioAutenticado actor) {
        Usuario usuario = buscar(id);
        validarPassword(request.password(), false);

        if (usuarios.existsByCorreoInstitucionalIgnoreCaseAndIdNot(request.correo(), id)) {
            throw correoDuplicado(request.correo());
        }

        Rol nuevoRol = buscarRol(request.rolId());
        boolean nuevoActivo = request.activo() == null
                ? Boolean.TRUE.equals(usuario.getActivo())
                : request.activo();

        validarProteccionAdmin(usuario, nuevoRol, nuevoActivo, actor);

        Area area = resolverArea(nuevoRol, request.areaId());

        usuario.setNombres(request.nombres());
        usuario.setCorreoInstitucional(request.correo());
        if (request.password() != null) {
            usuario.setPasswordHash(passwordEncoder.encode(request.password()));
        }
        usuario.setRol(nuevoRol);
        usuario.setArea(area);
        usuario.setActivo(nuevoActivo);

        try {
            Usuario actualizado = usuarios.saveAndFlush(usuario);
            log.info("Usuario administrativo actualizado id={} rol={} activo={}",
                    actualizado.getId(), nuevoRol.getNombre(), actualizado.getActivo());
            return UsuarioAdminResponse.from(actualizado);
        } catch (DataIntegrityViolationException ex) {
            throw correoDuplicado(request.correo());
        }
    }

    @Transactional
    public UsuarioAdminResponse cambiarEstado(Long id, CambiarEstadoUsuarioRequest request, UsuarioAutenticado actor) {
        Usuario usuario = buscar(id);
        validarProteccionAdmin(usuario, usuario.getRol(), request.activo(), actor);

        usuario.setActivo(request.activo());
        Usuario actualizado = usuarios.saveAndFlush(usuario);
        log.info("Estado de usuario actualizado id={} activo={}", actualizado.getId(), actualizado.getActivo());
        return UsuarioAdminResponse.from(actualizado);
    }

    private Usuario buscar(Long id) {
        return usuarios.findConRelacionesById(id)
                .orElseThrow(() -> new ResourceNotFoundException("No encontramos el usuario solicitado."));
    }

    private Rol buscarRol(Long rolId) {
        return roles.findById(rolId)
                .orElseThrow(() -> new FieldValidationException("rolId", "El rol seleccionado no existe."));
    }

    private Area resolverArea(Rol rol, Long areaId) {
        boolean requiereArea = RolNombre.TECNICO.equals(rol.getNombre())
                || RolNombre.SUPERVISOR.equals(rol.getNombre());

        if (RolNombre.ESTUDIANTE.equals(rol.getNombre())) {
            return null;
        }
        if (areaId == null) {
            if (requiereArea) {
                throw new FieldValidationException("areaId", "Selecciona un área responsable para este rol.");
            }
            return null;
        }
        Area area = areas.findById(areaId)
                .orElseThrow(() -> new FieldValidationException("areaId", "El área seleccionada no existe."));
        if (!Boolean.TRUE.equals(area.getActivo())) {
            throw new FieldValidationException("areaId", "El área seleccionada está inactiva.");
        }
        return area;
    }

    private void validarPassword(String password, boolean obligatoria) {
        if (password == null) {
            if (obligatoria) {
                throw new FieldValidationException("password", "Escribe una contraseña inicial.");
            }
            return;
        }
        if (password.length() < MIN_PASSWORD) {
            throw new FieldValidationException("password",
                    "La contraseña debe tener al menos " + MIN_PASSWORD + " caracteres.");
        }
    }

    private void validarProteccionAdmin(Usuario objetivo, Rol nuevoRol, boolean nuevoActivo, UsuarioAutenticado actor) {
        boolean esMismoUsuario = actor != null && Objects.equals(objetivo.getId(), actor.id());
        boolean eraAdminActivo = RolNombre.ADMINISTRADOR.equals(objetivo.getRol().getNombre())
                && Boolean.TRUE.equals(objetivo.getActivo());
        boolean seguiraSiendoAdminActivo = RolNombre.ADMINISTRADOR.equals(nuevoRol.getNombre()) && nuevoActivo;

        if (esMismoUsuario && !nuevoActivo) {
            throw new BusinessRuleException("No puedes desactivar tu propia cuenta.");
        }
        if (esMismoUsuario && !RolNombre.ADMINISTRADOR.equals(nuevoRol.getNombre())) {
            throw new BusinessRuleException("No puedes quitarte tu propio rol de administrador.");
        }
        if (eraAdminActivo && !seguiraSiendoAdminActivo
                && usuarios.countByRolNombreAndActivoTrue(RolNombre.ADMINISTRADOR) <= 1) {
            throw new BusinessRuleException("Debe quedar al menos un administrador activo en el sistema.");
        }
    }

    private static BusinessRuleException correoDuplicado(String correo) {
        return new BusinessRuleException("Ya existe un usuario registrado con el correo \"" + correo + "\".");
    }

    private static Map<Long, Long> mapearConteos(List<Object[]> filas) {
        Map<Long, Long> mapa = new HashMap<>();
        if (filas == null) {
            return mapa;
        }
        for (Object[] fila : filas) {
            if (fila[0] != null && fila[1] != null) {
                mapa.put(((Number) fila[0]).longValue(), ((Number) fila[1]).longValue());
            }
        }
        return mapa;
    }
}