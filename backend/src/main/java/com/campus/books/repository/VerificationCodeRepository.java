package com.campus.books.repository;

import com.campus.books.entity.VerificationCode;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Optional;

public interface VerificationCodeRepository extends JpaRepository<VerificationCode, Long> {
    Optional<VerificationCode> findFirstByEmailAndPurposeOrderByIdDesc(String email, String purpose);

    @Modifying
    @Query("delete from VerificationCode vc where vc.email=:email")
    void deleteByEmail(@Param("email") String email);
}
