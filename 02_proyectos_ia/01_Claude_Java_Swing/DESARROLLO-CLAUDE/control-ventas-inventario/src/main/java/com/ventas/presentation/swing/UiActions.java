package com.ventas.presentation.swing;

import com.ventas.domain.exception.DomainException;
import com.ventas.domain.exception.InsufficientStockException;
import com.ventas.domain.exception.PaymentRejectedException;
import java.awt.Component;
import java.awt.Font;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.JOptionPane;
import javax.swing.JTextArea;
import javax.swing.SwingWorker;

/** Diálogos de retroalimentación y ejecución en segundo plano para mantener la interfaz siempre fluida. */
final class UiActions {

    private static final Logger LOG = Logger.getLogger(UiActions.class.getName());

    /** Qué hacer a continuación, según el tipo de error de negocio (el mensaje dice QUÉ pasó; esto, CÓMO seguir). */
    private static final Map<Class<? extends Throwable>, String> NEXT_STEP = Map.of(
            InsufficientStockException.class,
            "Reduce la cantidad en el carrito o reabastece el producto.",
            PaymentRejectedException.class,
            "No se cobró nada ni se descontó stock. Revisa los datos o elige otro método de pago.");

    private UiActions() {
    }

    static void showMessage(Component parent, String title, String message) {
        JOptionPane.showMessageDialog(parent, message, title, JOptionPane.INFORMATION_MESSAGE);
    }

    static void showReceipt(Component parent, String title, String receipt) {
        JOptionPane.showMessageDialog(parent, receiptArea(receipt), title, JOptionPane.INFORMATION_MESSAGE);
    }

    static JTextArea receiptArea(String text) {
        JTextArea area = new JTextArea(text);
        area.setEditable(false);
        area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 13));
        area.setBorder(UiTheme.padding(8));
        return area;
    }

    /** Errores de negocio: mensaje claro y siguiente paso. Errores técnicos: aviso genérico y detalle en el log. */
    static void showError(Component parent, Throwable error) {
        if (error instanceof DomainException) {
            String nextStep = NEXT_STEP.getOrDefault(error.getClass(), "");
            JOptionPane.showMessageDialog(parent, (error.getMessage() + "\n" + nextStep).trim(),
                    "No se pudo completar la acción", JOptionPane.WARNING_MESSAGE);
            return;
        }
        LOG.log(Level.SEVERE, "Error inesperado en la interfaz", error);
        JOptionPane.showMessageDialog(parent,
                "Ocurrió un error inesperado. El detalle quedó registrado en la carpeta logs.",
                "Error inesperado", JOptionPane.ERROR_MESSAGE);
    }

    /** Ejecuta {@code work} fuera del hilo de la interfaz y entrega el resultado (o el error) de vuelta en él. */
    static <T> void runAsync(Supplier<T> work, Consumer<T> onSuccess, Consumer<Throwable> onFailure) {
        new SwingWorker<T, Void>() {
            @Override
            protected T doInBackground() {
                return work.get();
            }

            @Override
            protected void done() {
                try {
                    onSuccess.accept(get());
                } catch (ExecutionException e) {
                    onFailure.accept(e.getCause());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    onFailure.accept(e);
                }
            }
        }.execute();
    }
}
