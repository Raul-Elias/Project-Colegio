package com.colegio.project.controller;

import com.colegio.project.model.Docente;
import com.colegio.project.service.AuthService;
import com.colegio.project.service.DocenteService;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/docentes")
public class DocenteController {

    @Autowired
    private DocenteService docenteService;
    @Autowired
    private AuthService authService;

    @GetMapping
    public ResponseEntity<List<Docente>> listar() {
        return ResponseEntity.ok(docenteService.listarTodos());
    }

    @PostMapping
    public ResponseEntity<?> crear(@Valid @RequestBody Docente docente) {
        if (docenteService.dniEnUso(docente.getDni(), null)) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("mensaje", "Ya existe un docente con ese DNI"));
        }
        if (authService.existeCorreo(docente.getCorreo())) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("mensaje", "Ya existe una cuenta con ese correo"));
        }
        docente.setId(null);
        Docente guardado = docenteService.guardar(docente);
        // Cuenta de acceso: usuario = correo, clave inicial = DNI (se cambia en el primer ingreso)
        authService.crear(guardado.getCorreo(), guardado.getDni(), "DOCENTE");
        return ResponseEntity.status(HttpStatus.CREATED).body(guardado);
    }

    @PutMapping("/{id}")
    public ResponseEntity<?> actualizar(@PathVariable Long id, @Valid @RequestBody Docente datos) {
        Optional<Docente> existente = docenteService.buscarPorId(id);
        if (existente.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("mensaje", "El docente no existe"));
        }
        if (docenteService.dniEnUso(datos.getDni(), id)) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("mensaje", "Ya existe otro docente con ese DNI"));
        }
        Docente docente = existente.get();
        String correoViejo = docente.getCorreo();
        if (!correoViejo.equalsIgnoreCase(datos.getCorreo()) && authService.existeCorreo(datos.getCorreo())) {
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("mensaje", "Ya existe una cuenta con ese correo"));
        }
        docente.setDni(datos.getDni());
        docente.setNombres(datos.getNombres());
        docente.setEspecialidad(datos.getEspecialidad());
        docente.setCorreo(datos.getCorreo());
        docente.setTelefono(datos.getTelefono());
        Docente guardado = docenteService.guardar(docente);
        authService.renombrar(correoViejo, guardado.getCorreo());
        return ResponseEntity.ok(guardado);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<?> eliminar(@PathVariable Long id) {
        Optional<Docente> existente = docenteService.buscarPorId(id);
        if (existente.isEmpty()) {
            return ResponseEntity.status(HttpStatus.NOT_FOUND)
                    .body(Map.of("mensaje", "El docente no existe"));
        }
        String correo = existente.get().getCorreo();
        docenteService.eliminar(id);
        authService.eliminar(correo, "DOCENTE");
        return ResponseEntity.ok(Map.of("mensaje", "Docente eliminado"));
    }
}