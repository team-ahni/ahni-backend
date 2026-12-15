package com.ahni.backend.entity;
import com.ahni.backend.domain.*;
import org.junit.jupiter.api.Test;
import java.util.UUID;
import static org.assertj.core.api.Assertions.*;
class StudentMajorAdmissionTest {
    private Student student(){return new Student(UUID.randomUUID(),"student@inha.edu",2023,EnrollmentStatus.ENROLLED,"학생");}
    @Test void storesAdmissionSemesterSeparatelyFromStudentEntryYear(){
        var major=new StudentMajor(student(),new Department("소프트웨어융합공학과"),MajorType.DOUBLE_MAJOR);
        major.setAdmissionPeriod(2025,AcademicTerm.FIRST);
        assertThat(major.getAdmissionYear()).isEqualTo(2025);assertThat(major.getStudent().getAdmissionYear()).isEqualTo(2023);
    }
    @Test void rejectsIncompleteFuturePreEntryOrSeasonalAdmission(){
        var major=new StudentMajor(student(),new Department("소프트웨어융합공학과"),MajorType.MINOR);
        assertThatThrownBy(()->major.setAdmissionPeriod(2025,null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(()->major.setAdmissionPeriod(2022,AcademicTerm.FIRST)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(()->major.setAdmissionPeriod(9999,AcademicTerm.FIRST)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(()->major.setAdmissionPeriod(2025,AcademicTerm.SUMMER)).isInstanceOf(IllegalArgumentException.class);
        assertThat(major.getAdmissionYear()).isNull();
    }
    @Test void primaryCannotHaveAMultiMajorAdmissionPeriod(){
        var major=new StudentMajor(student(),new Department("주전공"),MajorType.PRIMARY);
        assertThatThrownBy(()->major.setAdmissionPeriod(2025,AcademicTerm.FIRST)).isInstanceOf(IllegalArgumentException.class);
    }
}
