package com.ventas.infrastructure.logging;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.logging.FileHandler;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.logging.SimpleFormatter;

/**
 * Configura la trazabilidad: toda operación crítica se registra en consola y en {@code logs/auditoria-ventas-N.log}
 * (rotación de 3 archivos de 1 MB). Usa solo java.util.logging, sin dependencias externas.
 */
public final class LoggingConfigurator {

    /** Referencia fuerte: evita que el LogManager (que guarda referencias débiles) descarte la configuración. */
    private static final Logger APP_LOGGER = Logger.getLogger("com.ventas");

    private LoggingConfigurator() {
    }

    public static void configure() {
        System.setProperty("java.util.logging.SimpleFormatter.format",
                "%1$tF %1$tT | %4$-7s | %3$s | %5$s%6$s%n");
        APP_LOGGER.setLevel(Level.INFO);
        try {
            Files.createDirectories(Path.of("logs"));
            FileHandler file = new FileHandler("logs/auditoria-ventas-%g.log", 1_048_576, 3, true);
            file.setEncoding(StandardCharsets.UTF_8.name());
            file.setFormatter(new SimpleFormatter());
            APP_LOGGER.addHandler(file);
        } catch (IOException e) {
            APP_LOGGER.log(Level.WARNING, "No se pudo crear el archivo de auditoría; se registrará solo en consola.", e);
        }
    }
}
