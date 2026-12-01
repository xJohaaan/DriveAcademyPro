package com.driveacademy.pro.controller;

import com.driveacademy.pro.model.ClasePractica;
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
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.security.Principal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.List;

@Controller
@RequestMapping("/estudiante")
public class EstudianteController {

    private static final DateTimeFormatter FORMATO_INPUT = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm");

    private final UsuarioRepository usuarioRepository;
    private final VehiculoRepository vehiculoRepository;
    private final ClasePracticaRepository clasePracticaRepository;
    private final PagoMatriculaRepository pagoMatriculaRepository;

    public EstudianteController(UsuarioRepository usuarioRepository,
                                VehiculoRepository vehiculoRepository,
                                ClasePracticaRepository clasePracticaRepository,
                                PagoMatriculaRepository pagoMatriculaRepository) {
        this.usuarioRepository = usuarioRepository;
        this.vehiculoRepository = vehiculoRepository;
        this.clasePracticaRepository = clasePracticaRepository;
        this.pagoMatriculaRepository = pagoMatriculaRepository;
    }

    @GetMapping("/dashboard")
    public String dashboard(Principal principal, Model model) {
        Usuario estudiante = usuarioActual(principal);
        String categoria = estudiante.getLicenciaCategoria();

        // Solo se ofrecen instructores de la misma categoría de licencia del estudiante.
        List<Usuario> instructores = usuarioRepository.findByRolNombreOrderByNombreCompletoAsc(Rol.INSTRUCTOR).stream()
                .filter(i -> categoria == null || categoria.equals(i.getLicenciaCategoria()))
                .toList();
        List<Vehiculo> vehiculos = vehiculoRepository.findByEstadoOrderByMarcaAsc(Vehiculo.DISPONIBLE);
        List<ClasePractica> misClases = clasePracticaRepository.findByEstudianteIdOrderByFechaHoraDesc(estudiante.getId());

        int horasPagadas = pagoMatriculaRepository.sumarHorasPorEstudiante(estudiante.getId());
        int horasUsadas = horasUsadas(estudiante.getId());

        model.addAttribute("usuario", estudiante);
        model.addAttribute("instructores", instructores);
        model.addAttribute("vehiculos", vehiculos);
        model.addAttribute("misClases", misClases);
        model.addAttribute("horasPagadas", horasPagadas);
        model.addAttribute("horasUsadas", horasUsadas);
        model.addAttribute("saldoHoras", horasPagadas - horasUsadas);
        model.addAttribute("fechaMinima", LocalDateTime.now().plusMinutes(1).truncatedTo(ChronoUnit.MINUTES).format(FORMATO_INPUT));
        return "estudiante-dashboard";
    }

    @PostMapping("/clases/agendar")
    public String agendarClase(@RequestParam Long instructorId,
                               @RequestParam Long vehiculoId,
                               @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) LocalDateTime fechaHora,
                               @RequestParam String tema,
                               Principal principal,
                               RedirectAttributes redirectAttributes) {
        Usuario estudiante = usuarioActual(principal);
        Usuario instructor = usuarioRepository.findById(instructorId).orElse(null);
        Vehiculo vehiculo = vehiculoRepository.findById(vehiculoId).orElse(null);

        String error = validarClase(estudiante, instructor, vehiculo, fechaHora, tema);
        if (error != null) {
            redirectAttributes.addFlashAttribute("error", error);
            return "redirect:/estudiante/dashboard";
        }

        clasePracticaRepository.save(new ClasePractica(estudiante, instructor, vehiculo, fechaHora, tema.trim()));
        redirectAttributes.addFlashAttribute("exito", "Clase práctica agendada correctamente.");
        return "redirect:/estudiante/dashboard";
    }

    @PostMapping("/clases/{id}/cancelar")
    public String cancelarClase(@PathVariable Long id,
                                Principal principal,
                                RedirectAttributes redirectAttributes) {
        Usuario estudiante = usuarioActual(principal);
        ClasePractica clase = clasePracticaRepository.findById(id).orElse(null);

        if (clase == null || !clase.getEstudiante().getId().equals(estudiante.getId())) {
            redirectAttributes.addFlashAttribute("error", "No se encontró la clase solicitada.");
            return "redirect:/estudiante/dashboard";
        }
        if (!ClasePractica.PROGRAMADA.equals(clase.getEstado())) {
            redirectAttributes.addFlashAttribute("error", "Solo puedes cancelar clases en estado PROGRAMADA.");
            return "redirect:/estudiante/dashboard";
        }

        clase.setEstado(ClasePractica.CANCELADA);
        clasePracticaRepository.save(clase);

        redirectAttributes.addFlashAttribute("exito", "Clase cancelada correctamente. La hora vuelve a tu saldo.");
        return "redirect:/estudiante/dashboard";
    }

    /**
     * Reglas para agendar una clase. Devuelve el mensaje de error, o null si la clase es válida.
     * (Mismas reglas que en RecepcionController#asignarClase.)
     */
    private String validarClase(Usuario estudiante, Usuario instructor, Vehiculo vehiculo,
                                LocalDateTime fechaHora, String tema) {
        if (instructor == null || !Rol.INSTRUCTOR.equals(instructor.getRol().getNombre())) {
            return "El instructor seleccionado no es válido.";
        }
        if (vehiculo == null || !Vehiculo.DISPONIBLE.equals(vehiculo.getEstado())) {
            return "El vehículo seleccionado no está disponible.";
        }
        if (tema == null || tema.isBlank()) {
            return "Debes indicar el tema de la clase.";
        }
        if (!fechaHora.isAfter(LocalDateTime.now())) {
            return "La fecha y hora de la clase debe ser posterior al momento actual.";
        }
        String categoria = estudiante.getLicenciaCategoria();
        if (categoria != null && !categoria.equals(instructor.getLicenciaCategoria())) {
            return "El instructor " + instructor.getNombreCompleto() + " no enseña la categoría " + categoria + ".";
        }
        int saldo = pagoMatriculaRepository.sumarHorasPorEstudiante(estudiante.getId()) - horasUsadas(estudiante.getId());
        if (saldo < ClasePractica.DURACION_HORAS) {
            return "No tienes horas disponibles. Solicita en recepción un paquete de horas.";
        }

        LocalDateTime desde = fechaHora.minusHours(ClasePractica.DURACION_HORAS);
        LocalDateTime hasta = fechaHora.plusHours(ClasePractica.DURACION_HORAS);
        if (clasePracticaRepository.vehiculoOcupado(vehiculo.getId(), desde, hasta)) {
            return "Cruce de horario: el vehículo " + vehiculo.getPlaca() + " ya tiene una clase en ese horario.";
        }
        if (clasePracticaRepository.instructorOcupado(instructor.getId(), desde, hasta)) {
            return "Cruce de horario: el instructor " + instructor.getNombreCompleto() + " ya tiene una clase en ese horario.";
        }
        if (clasePracticaRepository.estudianteOcupado(estudiante.getId(), desde, hasta)) {
            return "Cruce de horario: ya tienes otra clase en ese horario.";
        }
        return null;
    }

    private int horasUsadas(Long estudianteId) {
        long clases = clasePracticaRepository.countByEstudianteIdAndEstadoIn(
                estudianteId, List.of(ClasePractica.PROGRAMADA, ClasePractica.COMPLETADA));
        return (int) clases * ClasePractica.DURACION_HORAS;
    }

    private Usuario usuarioActual(Principal principal) {
        return usuarioRepository.findByEmail(principal.getName())
                .orElseThrow(() -> new UsernameNotFoundException("Usuario no encontrado: " + principal.getName()));
    }
}
