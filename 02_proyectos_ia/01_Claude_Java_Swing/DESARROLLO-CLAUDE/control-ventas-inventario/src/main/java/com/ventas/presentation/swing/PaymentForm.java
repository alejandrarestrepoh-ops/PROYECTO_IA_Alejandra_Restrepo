package com.ventas.presentation.swing;

import com.ventas.application.payment.PaymentDetails;
import com.ventas.domain.exception.ValidationException;
import com.ventas.domain.model.PaymentMethod;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;

/** Formulario de pago que cambia sus campos según el método elegido y construye los datos para la estrategia. */
final class PaymentForm {

    private static final DateTimeFormatter EXPIRY_FORMAT = DateTimeFormatter.ofPattern("MM/yy");
    private static final int LABEL_WIDTH = 130;

    private final JPanel root = new JPanel(new BorderLayout(0, 6));
    private final CardLayout cardLayout = new CardLayout();
    private final JPanel forms = new JPanel(cardLayout);
    private final JComboBox<PaymentMethod> methodCombo = new JComboBox<>(PaymentMethod.values());

    private final JTextField cardNumber = new JTextField();
    private final JTextField cardHolder = new JTextField();
    private final JTextField cardExpiry = new JTextField();
    private final JPasswordField cardCvv = new JPasswordField();
    private final JTextField paypalEmail = new JTextField();
    private final JTextField bankName = new JTextField();
    private final JTextField transferReference = new JTextField();

    PaymentForm() {
        root.setBorder(UiTheme.titled("Pago"));
        UiTheme.setLabeler(methodCombo, PaymentMethod::label);
        forms.add(cardForm(), PaymentMethod.CARD.name());
        forms.add(paypalForm(), PaymentMethod.PAYPAL.name());
        forms.add(transferForm(), PaymentMethod.BANK_TRANSFER.name());
        methodCombo.addActionListener(e -> cardLayout.show(forms, selectedMethod().name()));
        root.add(row("Método de pago", methodCombo), BorderLayout.NORTH);
        root.add(forms, BorderLayout.CENTER);
    }

    JComponent component() {
        return root;
    }

    /**
     * Construye los datos del método elegido.
     *
     * @throws ValidationException si el vencimiento de la tarjeta no tiene el formato MM/AA
     */
    PaymentDetails buildDetails() {
        return switch (selectedMethod()) {
            case CARD -> new PaymentDetails.Card(cardNumber.getText(), cardHolder.getText().trim(),
                    parseExpiry(cardExpiry.getText()), new String(cardCvv.getPassword()));
            case PAYPAL -> new PaymentDetails.PayPal(paypalEmail.getText().trim());
            case BANK_TRANSFER -> new PaymentDetails.BankTransfer(bankName.getText().trim(),
                    transferReference.getText().trim());
        };
    }

    void clear() {
        for (JTextField field : List.of(cardNumber, cardHolder, cardExpiry, cardCvv, paypalEmail, bankName,
                transferReference)) {
            field.setText("");
        }
        methodCombo.setSelectedItem(PaymentMethod.CARD);
    }

    private PaymentMethod selectedMethod() {
        return (PaymentMethod) methodCombo.getSelectedItem();
    }

    private static YearMonth parseExpiry(String text) {
        try {
            return YearMonth.parse(text.trim(), EXPIRY_FORMAT);
        } catch (DateTimeParseException e) {
            throw new ValidationException("La fecha de vencimiento debe tener el formato MM/AA, por ejemplo 12/30.");
        }
    }

    private JPanel cardForm() {
        return form("Datos de prueba: tarjeta 4111 1111 1111 1111, vence 12/30, CVV 123. Para simular un rechazo, usa la tarjeta 4000 0000 0000 0002.",
                row("Número de tarjeta", cardNumber), row("Titular", cardHolder),
                row("Vence (MM/AA)", cardExpiry), row("CVV", cardCvv));
    }

    private JPanel paypalForm() {
        return form("Datos de prueba: cualquier correo válido. Para simular saldo insuficiente, usa un correo que termine en @sinfondos.test.",
                row("Correo de PayPal", paypalEmail));
    }

    private JPanel transferForm() {
        return form("Datos de prueba: la referencia debe tener de 6 a 20 letras o números, por ejemplo TRF123456.",
                row("Banco de origen", bankName), row("Referencia", transferReference));
    }

    private static JPanel form(String hint, JComponent... rows) {
        JPanel grid = new JPanel(new GridLayout(0, 1, 0, 6));
        for (JComponent row : rows) {
            grid.add(row);
        }
        JPanel panel = new JPanel(new BorderLayout(0, 6));
        panel.add(grid, BorderLayout.CENTER);
        panel.add(UiTheme.mutedLabel("<html><body style='width:420px'>" + hint + "</body></html>"),
                BorderLayout.SOUTH);
        return panel;
    }

    private static JPanel row(String label, JComponent field) {
        JLabel caption = new JLabel(label);
        caption.setPreferredSize(new Dimension(LABEL_WIDTH, 24));
        JPanel row = new JPanel(new BorderLayout(8, 0));
        row.add(caption, BorderLayout.WEST);
        row.add(field, BorderLayout.CENTER);
        return row;
    }
}
