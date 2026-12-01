package com.driveacademy.pro.controller;

import com.driveacademy.pro.model.ClasePractica;
import com.driveacademy.pro.model.PagoMatricula;
import com.driveacademy.pro.model.Rol;
import com.driveacademy.pro.model.Usuario;
import com.driveacademy.pro.model.Vehiculo;
import com.driveacademy.pro.repository.ClasePracticaRepository;
import com.driveacademy.pro.repository.PagoMatriculaRepository;
import com.driveacademy.pro.repository.UsuarioRepository;
import com.driveacademy.pro.repository.VehiculoRepository;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Controller
@RequestMapping("/recepcion")
public class RecepcionController {

    private static final DateTimeFormatter FORMATO_INPUT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");

    private final UsuarioRepository usuarioRepository;
    private final VehiculoRepository vehiculoRepository;
    private final PagoMatriculaRepository pagoMatriculaRepository;
    private final ClasePracticaRepository clasePracticaRepository;

    public RecepcionController(UsuarioRepository usuarioRepository,
                               VehiculoRepository vehiculoRepository,
                               PagoMatriculaRepository pagoMatriculaRepository,
                               ClasePracticaRepository clasePracticaRepository) {
        this.usuarioRepository = usuarioRepository;
        this.vehiculoRepository = vehiculoRepository;
        this.pagoMatriculaRepository = pagoMatriculaRepository;
        this.clasePracticaRepository = clasePracticaRepository;
    }

    @GetMapping("/dashboard")
    public String dashboard(Principal principal, Model model) {
        List<Usuario> estudiantes = usuarioRepository.findByRolNombreOrderByNombreCompletoAsc(Rol.ESTUDIANTE);
        List<Usuario> instructores = usuarioRepository.findByRolNombreOrderByNombreCompletoAsc(Rol.INSTRUCTOR);
        List<Vehiculo> vehiculosDisponibles = vehiculoRepository.findByEstadoOrderByMarcaAsc(Vehiculo.DISPONIBLE);

        // Saldo de horas de cada estudiante: horas pagadas - horas de clases programadas o completadas.
        Map<Long, Integer> saldos = new HashMap<>();
        for (Usuario e : estudiantes) {
            saldos.put(e.getId(), saldoHoras(e.getId()));
        }

        model.addAttribute("usuario", usuarioActual(principal));
        model.addAttribute("totalEstudiantes", estudiantes.size());
        model.addAttribute("totalInstructores", instructores.size());
        model.addAttribute("totalVehiculosDisponibles", vehiculosDisponibles.size());
        model.addAttribute("totalRecaudado", pagoMatriculaRepository.sumarTotalRecaudado());
        model.addAttribute("estudiantes", estudiantes);
        model.addAttribute("saldos", saldos);
        model.addAttribute("instructores", instructores);
        model.addAttribute("vehiculosDisponibles", vehiculosDisponibles);
        model.addAttribute("pagos", pagoMatriculaRepository.findAllByOrderByFechaPagoDesc());
        model.addAttribute("clases", clasePracticaRepository.findAllByOrderByFechaHoraDesc());
        model.addAttribute("fechaMinima", LocalDateTime.now().plusMinutes(1).truncatedTo(ChronoUnit.MINUTES).format(FORMATO_INPUT));
        return "recepcion-dashboard";
    }

    @PostMapping("/pagos/guardar")
    public String guardarPago(@RequestParam Long estudianteId,
                              @RequestParam String concepto,
                              @RequestParam Double monto,
                              @RequestParam Integer horasIncluidas,
                              Principal principal,
                              RedirectAttributes redirectAttributes) {
        Usuario estudiante = usuarioRepository.findById(estudianteId).orElse(null);

        if (estudiante == null || !Rol.ESTUDIANTE.equals(estudiante.getRol().getNombre())) {
            redirectAttributes.addFlashAttribute("error", "Estudiante no válido.");
            return "redirect:/recepcion/dashboard";
        }
        if (concepto.isBlank() || monto == null || monto <= 0 || horasIncluidas == null || horasIncluidas <= 0) {
            redirectAttributes.addFlashAttribute("error", "Ingresa un concepto, monto y horas válidas mayores a 0.");
            return "redirect:/recepcion/dashboard";
        }

        Usuario recepcionista = usuarioActual(principal);
        PagoMatricula pago = new PagoMatricula(
                estudiante, recepcionista, concepto.trim(), monto, horasIncluidas, LocalDateTime.now());
        pagoMatriculaRepository.save(pago);

        redirectAttributes.addFlashAttribute("exito",
                "Pago registrado para " + estudiante.getNombreCompleto() + " (" + horasIncluidas + " horas). "
                        + "Saldo actual: " + saldoHoras(estudiante.getId()) + " h.");
        return "redirect:/recepcion/dashboard";
    }

    @PostMapping("/clases/asignar")
    public String asignarClase(@RequestParam Long estudianteId,
                               @RequestParam Long instructorId,
                               @RequestParam Long vehiculoId,
                               @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime fechaHora,
                               @RequestParam String tema,
                               RedirectAttributes redirectAttributes) {
        Usuario estudiante = usuarioRepository.findById(estudianteId).orElse(null);
        Usuario instructor = usuarioRepository.findById(instructorId).orElse(null);
        Vehiculo vehiculo = vehiculoRepository.findById(vehiculoId).orElse(null);

        String error = validarClase(estudiante, instructor, vehiculo, fechaHora, tema);
        if (error != null) {
            redirectAttributes.addFlashAttribute("error", error);
            return "redirect:/recepcion/dashboard";
        }

        clasePracticaRepository.save(new ClasePractica(estudiante, instructor, vehiculo, fechaHora, tema.trim()));
        redirectAttributes.addFlashAttribute("exito",
                "Clase asignada a " + estudiante.getNombreCompleto() + " con " + instructor.getNombreCompleto() + ".");
        return "redirect:/recepcion/dashboard";
    }

    /**
     * Reglas para asignar una clase. Devuelve el mensaje de error, o null si la clase es válida.
     * (Mismas reglas que en EstudianteController#agendarClase.)
     */
    private String validarClase(Usuario estudiante, Usuario instructor, Vehiculo vehiculo,
                                LocalDateTime fechaHora, String tema) {
        if (estudiante == null || !Rol.ESTUDIANTE.equals(estudiante.getRol().getNombre())) {
            return "Selecciona un estudiante válido.";
        }
        if (instructor == null || !Rol.INSTRUCTOR.equals(instructor.getRol().getNombre())) {
            return "Selecciona un instructor válido.";
        }
        if (vehiculo == null || !Vehiculo.DISPONIBLE.equals(vehiculo.getEstado())) {
            return "El vehículo seleccionado no está disponible.";
        }
        if (tema == null || tema.isBlank()) {
            return "Indica el tema de la clase práctica.";
        }
        if (!fechaHora.isAfter(LocalDateTime.now())) {
            return "La fecha y hora de la clase debe ser posterior al momento actual.";
        }
        String categoria = estudiante.getLicenciaCategoria();
        if (categoria != null && !categoria.equals(instructor.getLicenciaCategoria())) {
            return "El instructor " + instructor.getNombreCompleto() + " no enseña la categoría "
                    + categoria + " de " + estudiante.getNombreCompleto() + ".";
        }
        if (saldoHoras(estudiante.getId()) < ClasePractica.DURACION_HORAS) {
            return estudiante.getNombreCompleto() + " no tiene horas disponibles. Registra primero un pago.";
        }

        LocalDateTime desde = fechaHora.minusHours(ClasePractica.DURACION_HORAS);
        LocalDateTime hasta = fechaHora.plusHours(ClasePractica.DURACION_HORAS);
        if (clasePracticaRepository.vehiculoOcupado(vehiculo.getId(), desde, hasta)) {
            return "El vehículo " + vehiculo.getPlaca() + " ya tiene una clase en ese horario.";
        }
        if (clasePracticaRepository.instructorOcupado(instructor.getId(), desde, hasta)) {
            return "El instructor " + instructor.getNombreCompleto() + " ya tiene una clase en ese horario.";
        }
        if (clasePracticaRepository.estudianteOcupado(estudiante.getId(), desde, hasta)) {
            return estudiante.getNombreCompleto() + " ya tiene otra clase en ese horario.";
        }
        return null;
    }

    private int saldoHoras(Long estudianteId) {
        int pagadas = pagoMatriculaRepository.sumarHorasPorEstudiante(estudianteId);
        long clases = clasePracticaRepository.countByEstudianteIdAndEstadoIn(
                estudianteId, List.of(ClasePractica.PROGRAMADA, ClasePractica.COMPLETADA));
        return pagadas - (int) clases * ClasePractica.DURACION_HORAS;
    }

    private Usuario usuarioActual(Principal principal) {
        return usuarioRepository.findByEmail(principal.getName())
                .orElseThrow(() -> new UsernameNotFoundException("Usuario no encontrado: " + principal.getName()));
    }
}
