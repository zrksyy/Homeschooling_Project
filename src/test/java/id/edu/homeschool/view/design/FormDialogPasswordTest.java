package id.edu.homeschool.view.design;

import java.util.List;
import java.util.Map;
import javax.swing.JPasswordField;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;

/**
 * Regression test for the change-password form: {@link JPasswordField} extends
 * {@code JTextField}, so collecting the text branch first turned every password into a
 * trimmed String that {@link FormDialog#password} then discarded as empty.
 */
class FormDialogPasswordTest {

    @Test void passwordFieldsAreCollectedAsCharArraysWithoutTrimming() {
        FormDialog.Field current = FormDialog.Field.password("current", "Kata sandi saat ini");
        FormDialog.Field name = FormDialog.Field.text("name", "Nama", "  Dimas  ");
        ((JPasswordField) current.editor()).setText(" rahasia123 ");

        Map<String, Object> values = FormDialog.collect(List.of(current, name));

        assertInstanceOf(char[].class, values.get("current"));
        assertArrayEquals(" rahasia123 ".toCharArray(), FormDialog.password(values, "current"));
        assertEquals("Dimas", FormDialog.text(values, "name"));
    }
}
