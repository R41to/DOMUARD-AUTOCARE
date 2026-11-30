package com.iacademy.pms.controller;

import java.net.URI;
import io.swagger.v3.oas.annotations.Hidden;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/** Sends /app to the staff app's page (static/app/index.html). */
@Hidden
@RestController
public class StaffAppController {

    @GetMapping({"/app", "/app/"})
    public ResponseEntity<Void> app() {
        return ResponseEntity.status(HttpStatus.FOUND).location(URI.create("/app/index.html")).build();
    }
}
