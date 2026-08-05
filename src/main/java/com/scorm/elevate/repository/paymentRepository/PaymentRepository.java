package com.scorm.elevate.repository.paymentRepository;
import com.scorm.elevate.entity.payment.Payment;
import com.scorm.elevate.enums.PaymentStatus;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface PaymentRepository extends JpaRepository<Payment, UUID> {

	Page<Payment> findByStudent_IdOrderByCreatedAtDesc(UUID studentId, Pageable pageable);

	Optional<Payment> findByCartIdAndStatus(UUID cartId, PaymentStatus status);

	@Query("""
            SELECT CASE WHEN COUNT(p) > 0 THEN true ELSE false END
            FROM Payment p
            WHERE p.cart.id = :cartId
              AND p.status = 'COMPLETED'
            """)
	boolean existsSuccessfulPayment(@Param("cartId") UUID cartId);

	@Lock(LockModeType.PESSIMISTIC_WRITE)
	@Query("SELECT p FROM Payment p WHERE p.id = :id")
	Optional<Payment> findByIdForUpdate(@Param("id") UUID id);
}