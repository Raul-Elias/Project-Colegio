package com.colegio.project;

import com.colegio.project.model.Docente;
import com.colegio.project.repository.DocenteRepository;
import com.colegio.project.repository.UsuarioRepository;
import com.colegio.project.service.AuthService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Order(1)
public class DatosIniciales implements CommandLineRunner {

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private DocenteRepository docenteRepository;

    @Autowired
    private AuthService authService;

    @Override
    public void run(String... args) {
        if (usuarioRepository.findByCorreo("admin@colegio.com").isEmpty()) {
            authService.crear("admin@colegio.com", "Admin123", "ADMIN");
        }

        // Docentes ya registrados antes de existir las cuentas: se les crea su usuario (clave inicial = DNI)
        for (Docente d : docenteRepository.findAll()) {
            authService.crearSiNoExiste(d.getCorreo(), d.getDni(), "DOCENTE");
        }
    }
}
