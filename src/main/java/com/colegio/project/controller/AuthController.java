package com.colegio.project.controller;

import com.colegio.project.config.SesionInterceptor;
import com.colegio.project.model.Usuario;
import com.colegio.project.service.AuthService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Optional;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    public record LoginRequest(String correo, String password) {}

    public record CambioPasswordRequest(String correo, String passwordActual, String passwordNueva) {}

    public record AceptarTerminosRequest(String correo) {}

    public record CodigoRequest(String correo, String password, String codigo) {}

    @Autowired
    private AuthService authService;

    // Abre una sesión nueva en el servidor (la anterior, si había, se descarta)
    private void iniciarSesion(HttpServletRequest http, Usuario u) {
        HttpSession vieja = http.getSession(false);
        if (vieja != null) vieja.invalidate();
        HttpSession sesion = http.getSession(true);
        sesion.setAttribute(SesionInterceptor.CORREO, u.getCorreo());
        sesion.setMaxInactiveInterval(60 * 60);
    }

    private Map<String, Object> datosDeSesion(Usuario u) {
        return Map.of(
                "rol", u.getRol(),
                "primerIngreso", u.getPrimerIngreso(),
                "terminosAceptados", u.getTerminosAceptados(),
                "doblePasoActivo", authService.doblePasoActivo(u));
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginRequest req, HttpServletRequest http) {
        Optional<Usuario> opt = authService.autenticar(req.correo(), req.password());
        if (opt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("mensaje", "Correo o contraseña incorrectos"));
        }
        Usuario u = opt.get();
        // Con doble paso activo la sesión recién se abre cuando el código es correcto (/2fa/verificar)
        if (!authService.doblePasoActivo(u)) {
            iniciarSesion(http, u);
        }
        return ResponseEntity.ok(datosDeSesion(u));
    }

    @PostMapping("/logout")
    public ResponseEntity<?> logout(HttpServletRequest http) {
        HttpSession sesion = http.getSession(false);
        if (sesion != null) sesion.invalidate();
        return ResponseEntity.ok(Map.of("mensaje", "Sesión cerrada"));
    }

    @PostMapping("/cambiar-password")
    public ResponseEntity<?> cambiarPassword(@RequestBody CambioPasswordRequest req) {
        String error = authService.cambiarPassword(req.correo(), req.passwordActual(), req.passwordNueva());
        if (error != null) {
            return ResponseEntity.badRequest().body(Map.of("mensaje", error));
        }
        return ResponseEntity.ok(Map.of("mensaje", "Contraseña actualizada"));
    }

    @PostMapping("/aceptar-terminos")
    public ResponseEntity<?> aceptarTerminos(@RequestBody AceptarTerminosRequest req, HttpServletRequest http) {
        HttpSession sesion = http.getSession(false);
        Object enSesion = sesion == null ? null : sesion.getAttribute(SesionInterceptor.CORREO);
        if (enSesion == null || !enSesion.equals(req.correo())) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("mensaje", "Inicia sesión nuevamente"));
        }
        if (!authService.aceptarTerminos(req.correo())) {
            return ResponseEntity.badRequest().body(Map.of("mensaje", "Usuario no encontrado"));
        }
        return ResponseEntity.ok(Map.of("mensaje", "Términos aceptados"));
    }

    // ----- HU-04: verificación en dos pasos para la cuenta de administración -----

    // Paso 1: genera la clave que se agrega a la aplicación de autenticación
    @PostMapping("/2fa/configurar")
    public ResponseEntity<?> configurarDoblePaso(@RequestBody LoginRequest req) {
        Optional<Usuario> opt = authService.autenticar(req.correo(), req.password());
        if (opt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("mensaje", "Contraseña incorrecta"));
        }
        Usuario u = opt.get();
        if (!"ADMIN".equals(u.getRol())) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN)
                    .body(Map.of("mensaje", "Solo la cuenta de administración usa verificación en dos pasos"));
        }
        if (authService.doblePasoActivo(u)) {
            return ResponseEntity.badRequest()
                    .body(Map.of("mensaje", "La verificación en dos pasos ya está activada"));
        }
        String secreto = authService.generarSecreto(u);
        String etiqueta = URLEncoder.encode("Colegio:" + u.getCorreo(), StandardCharsets.UTF_8);
        String uri = "otpauth://totp/" + etiqueta + "?secret=" + secreto + "&issuer=Colegio";
        return ResponseEntity.ok(Map.of("secreto", secreto, "uri", uri));
    }

    // Paso 2: activa el doble paso al comprobar el primer código
    @PostMapping("/2fa/activar")
    public ResponseEntity<?> activarDoblePaso(@RequestBody CodigoRequest req) {
        Optional<Usuario> opt = authService.autenticar(req.correo(), req.password());
        if (opt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("mensaje", "Contraseña incorrecta"));
        }
        if (!"ADMIN".equals(opt.get().getRol()) || !authService.activarDoblePaso(opt.get(), req.codigo())) {
            return ResponseEntity.badRequest().body(Map.of("mensaje", "El código es incorrecto o venció"));
        }
        return ResponseEntity.ok(Map.of("mensaje", "Verificación en dos pasos activada"));
    }

    // En cada ingreso del administrador: valida contraseña y código
    @PostMapping("/2fa/verificar")
    public ResponseEntity<?> verificarDoblePaso(@RequestBody CodigoRequest req, HttpServletRequest http) {
        Optional<Usuario> opt = authService.autenticarConCodigo(req.correo(), req.password(), req.codigo());
        if (opt.isEmpty()) {
            return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                    .body(Map.of("mensaje", "Código incorrecto o vencido"));
        }
        iniciarSesion(http, opt.get());
        return ResponseEntity.ok(datosDeSesion(opt.get()));
    }
}