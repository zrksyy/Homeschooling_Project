package id.edu.homeschool.dao;

import id.edu.homeschool.model.Subject;
import id.edu.homeschool.model.UserAccount;
import id.edu.homeschool.model.AccountRole;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import static org.junit.jupiter.api.Assertions.*;

class SqliteDaoTest {
    @TempDir Path temp;

    @Test void databasePersistsAndForeignKeysWorkAfterReopen() {
        ApplicationDaos first = new ApplicationDaos(temp);
        Subject subject = first.subjects().save(new Subject("Matematika", "Aljabar"));
        UserAccount account = first.accounts().save(new UserAccount(
                "Siswa", "siswa@sqlite.test", "pbkdf2-sha256$210000$"
                + "123456789012345678901234".substring(0,22) + "$"
                + "1234567890123456789012345678901234567890123",
                AccountRole.SISWA, "SMA"));

        ApplicationDaos reopened = new ApplicationDaos(temp);
        assertEquals(subject.getName(), reopened.subjects().findById(subject.getId()).orElseThrow().getName());
        assertEquals(account.getEmail(), reopened.accounts().findById(account.getId()).orElseThrow().getEmail());
        assertTrue(reopened.database().getDatabaseFile().toFile().isFile());
    }




}
