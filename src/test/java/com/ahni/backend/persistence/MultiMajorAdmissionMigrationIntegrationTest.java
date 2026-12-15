package com.ahni.backend.persistence;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.*;
import org.testcontainers.containers.PostgreSQLContainer;
import java.sql.*;
import static org.junit.jupiter.api.Assertions.*;
@Tag("integration")
class MultiMajorAdmissionMigrationIntegrationTest {
    @Test void nullableMigrationPreservesExistingMajorsAndRejectsInvalidPairs() throws Exception {
        try(var pg=new PostgreSQLContainer<>("postgres:18")){
            pg.start();Flyway.configure().dataSource(pg.getJdbcUrl(),pg.getUsername(),pg.getPassword()).target("35").load().migrate();
            String before;
            try(var c=DriverManager.getConnection(pg.getJdbcUrl(),pg.getUsername(),pg.getPassword());var s=c.createStatement()){
                s.executeUpdate("INSERT INTO student(auth_user_id,email,admission_year,enrollment_status) VALUES(gen_random_uuid(),'test@inha.edu',2023,'ENROLLED')");
                s.executeUpdate("INSERT INTO student_major(student_id,department_id,major_type) SELECT s.id,d.id,'DOUBLE_MAJOR' FROM student s CROSS JOIN (SELECT id FROM department ORDER BY id LIMIT 1)d");
                try(var r=s.executeQuery("SELECT row_to_json(m)::text FROM student_major m")){r.next();before=r.getString(1);}
            }
            var f=Flyway.configure().dataSource(pg.getJdbcUrl(),pg.getUsername(),pg.getPassword()).target("36").load();assertEquals(1,f.migrate().migrationsExecuted);f.validate();
            try(var c=DriverManager.getConnection(pg.getJdbcUrl(),pg.getUsername(),pg.getPassword());var s=c.createStatement()){
                try(var r=s.executeQuery("SELECT (to_jsonb(m)-'admission_year'-'admission_term')::text, admission_year, admission_term FROM student_major m")){
                    r.next();assertNull(r.getObject(2));assertNull(r.getObject(3));
                    assertEquals(new tools.jackson.databind.ObjectMapper().readTree(before),new tools.jackson.databind.ObjectMapper().readTree(r.getString(1)));
                }
                assertEquals("23514",assertThrows(SQLException.class,()->s.executeUpdate("UPDATE student_major SET admission_year=2025")).getSQLState());
                assertEquals(1,s.executeUpdate("UPDATE student_major SET admission_year=2025,admission_term='FIRST'"));
                assertEquals("23514",assertThrows(SQLException.class,()->s.executeUpdate("UPDATE student_major SET admission_term='SUMMER'")).getSQLState());
                assertEquals("23514",assertThrows(SQLException.class,()->s.executeUpdate("UPDATE student_major SET major_type='PRIMARY'")).getSQLState());
            }
        }
    }
}
