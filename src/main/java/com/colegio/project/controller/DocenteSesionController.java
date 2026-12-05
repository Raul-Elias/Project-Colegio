package com.colegio.project.controller;

import com.colegio.project.config.SesionInterceptor;
import com.colegio.project.model.Docente;
import com.colegio.project.model.Horario;
import com.colegio.project.model.Seccion;
import com.colegio.project.service.DocenteService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.Optional;

// Portal del docente: todo sale del docente que inició sesión (nunca se recibe un id por parámetro)
@RestController
@RequestMapping("/api/docente")
public class DocenteSesionController {

    @Autowired
    private DocenteService docenteService;

    private Optional<Docente> actual(HttpServletRequest rq) {
        Object correo = rq.getAttribute(SesionInterceptor.ATTR_CORREO);
        return correo == null ? Optional.empty() : docenteService.buscarPorCorreo(correo.toString());
    }

    private ResponseEntity<?> sinDocente() {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(Map.of("mensaje", "Esta cuenta no tiene un docente asociado"));
    }

    @GetMapping("/me")
    public ResponseEntity<?> perfil(HttpServletRequest rq) {
        Optional<Docente> d = actual(rq);
        if (d.isEmpty()) return sinDocente();
        return ResponseEntity.ok(Map.of(
                "nombres", d.get().getNombres(),
                "especialidad", d.get().getEspecialidad(),
                "correo", d.get().getCorreo()));
    }

    @GetMapping("/mis-secciones")
    public ResponseEntity<?> misSecciones(HttpServletRequest rq) {
        Optional<Docente> d = actual(rq);
        if (d.isEmpty()) return sinDocente();
        List<Seccion> secciones = docenteService.seccionesDe(d.get().getId());
        return ResponseEntity.ok(secciones);
    }

    @GetMapping("/mi-horario")
    public ResponseEntity<?> miHorario(HttpServletRequest rq) {
        Optional<Docente> d = actual(rq);
        if (d.isEmpty()) return sinDocente();
        List<Horario> horario = docenteService.horarioDe(d.get().getId());
        return ResponseEntity.ok(horario);
    }
}
