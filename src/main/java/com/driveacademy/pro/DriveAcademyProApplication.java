package com.driveacademy.pro;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import java.util.TimeZone;

@SpringBootApplication
public class DriveAcademyProApplication {

    /** Zona horaria de la academia. Railway corre en UTC; sin esto las horas quedarían 5 h corridas. */
    public static final String ZONA_HORARIA = "America/Bogota";

    public static void main(String[] args) {
        TimeZone.setDefault(TimeZone.getTimeZone(ZONA_HORARIA));
        SpringApplication.run(DriveAcademyProApplication.class, args);
    }
}
