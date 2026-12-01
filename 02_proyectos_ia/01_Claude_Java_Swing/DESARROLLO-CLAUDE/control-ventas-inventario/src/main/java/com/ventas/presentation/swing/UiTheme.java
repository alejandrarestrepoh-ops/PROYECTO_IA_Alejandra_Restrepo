package com.ventas.presentation.swing;

import com.ventas.domain.model.Money;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.function.Function;
import java.util.logging.Level;
import java.util.logging.Logger;
import javax.swing.BorderFactory;
import javax.swing.DefaultListCellRenderer;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JSpinner;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.ListSelectionModel;
import javax.swing.SpinnerNumberModel;
import javax.swing.SwingConstants;
import javax.swing.UIManager;
import javax.swing.UnsupportedLookAndFeelException;
import javax.swing.border.Border;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableCellRenderer;

/** Identidad visual (paleta verde pino sobre neutros) y fábricas de componentes con estilo consistente. */
final class UiTheme {

    static final Color ACCENT = new Color(0x0F766E);
    static final Color MUTED = new Color(0x5B6472);
    static final Color DANGER = new Color(0xB42318);
    static final Color WARNING = new Color(0xB54708);
    static final Color SUCCESS = new Color(0x1B7F4B);

    private static final Color ACCENT_HOVER = new Color(0x0B5F59);
    private static final Color DISABLED_FILL = new Color(0xC5CCD6);
    private static final int ARC = 10;
    private static final Logger LOG = Logger.getLogger(UiTheme.class.getName());

    private UiTheme() {
    }

    /** Instala Nimbus (idéntico en todos los sistemas operativos) con la paleta de la aplicación. */
    static void install() {
        UIManager.put("nimbusBase", new Color(0x2F6F73));
        UIManager.put("nimbusSelectionBackground", ACCENT);
        UIManager.put("nimbusFocus", new Color(0x5FB3AE));
        UIManager.put("defaultFont", new Font(Font.SANS_SERIF, Font.PLAIN, 14));
        try {
            for (UIManager.LookAndFeelInfo info : UIManager.getInstalledLookAndFeels()) {
                if ("Nimbus".equals(info.getName())) {
                    UIManager.setLookAndFeel(info.getClassName());
                    return;
                }
            }
        } catch (ReflectiveOperationException | UnsupportedLookAndFeelException e) {
            LOG.log(Level.WARNING, "No se pudo aplicar el estilo Nimbus; se usará el predeterminado.", e);
        }
    }

    /** Botón de acción principal: relleno sólido que se ve igual en cualquier Look and Feel. */
    static JButton primaryButton(String text) {
        JButton button = new JButton(text) {
            private static final long serialVersionUID = 1L;

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D g2 = (Graphics2D) g.create();
                g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(fillFor(this));
                g2.fillRoundRect(0, 0, getWidth(), getHeight(), ARC, ARC);
                g2.dispose();
                super.paintComponent(g);
            }
        };
        button.setContentAreaFilled(false);
        button.setFocusPainted(false);
        button.setRolloverEnabled(true);
        button.setForeground(Color.WHITE);
        button.setFont(button.getFont().deriveFont(Font.BOLD));
        button.setBorder(BorderFactory.createEmptyBorder(9, 18, 9, 18));
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        return button;
    }

    /** Selector numérico de cantidades (mínimo 1) con un área de clic cómoda. */
    static JSpinner quantitySpinner(int initial, int max) {
        JSpinner spinner = new JSpinner(new SpinnerNumberModel(initial, 1, max, 1));
        spinner.setPreferredSize(new Dimension(84, 32));
        return spinner;
    }

    static Border padding(int size) {
        return BorderFactory.createEmptyBorder(size, size, size, size);
    }

    static Border titled(String title) {
        return BorderFactory.createCompoundBorder(BorderFactory.createTitledBorder(title), padding(8));
    }

    static JLabel mutedLabel(String text) {
        JLabel label = new JLabel(text);
        label.setForeground(MUTED);
        return label;
    }

    /** Aplica filas altas, selección simple y formato de dinero alineado a la derecha. */
    static void styleTable(JTable table, int... columnWidths) {
        table.setRowHeight(30);
        table.setFillsViewportHeight(true);
        table.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        table.getTableHeader().setReorderingAllowed(false);
        table.setDefaultRenderer(Money.class, moneyRenderer());
        for (int i = 0; i < columnWidths.length; i++) {
            table.getColumnModel().getColumn(i).setPreferredWidth(columnWidths[i]);
        }
    }

    static void onTextChange(JTextField field, Runnable action) {
        field.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                action.run();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                action.run();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                action.run();
            }
        });
    }

    /** Muestra en la lista desplegable el texto que produce {@code labeler} en lugar de {@code toString()}. */
    static <T> void setLabeler(JComboBox<T> combo, Function<T, String> labeler) {
        combo.setRenderer(new DefaultListCellRenderer() {
            private static final long serialVersionUID = 1L;

            @Override
            @SuppressWarnings("unchecked")
            public Component getListCellRendererComponent(JList<?> list, Object value, int index,
                                                          boolean selected, boolean focused) {
                String text = value == null ? "" : labeler.apply((T) value);
                return super.getListCellRendererComponent(list, text, index, selected, focused);
            }
        });
    }

    private static Color fillFor(JButton button) {
        if (!button.isEnabled()) {
            return DISABLED_FILL;
        }
        return button.getModel().isRollover() ? ACCENT_HOVER : ACCENT;
    }

    private static TableCellRenderer moneyRenderer() {
        DefaultTableCellRenderer delegate = new DefaultTableCellRenderer();
        delegate.setHorizontalAlignment(SwingConstants.RIGHT);
        return (table, value, selected, focused, row, column) ->
                delegate.getTableCellRendererComponent(table, Formats.money((Money) value), selected, focused, row, column);
    }
}
