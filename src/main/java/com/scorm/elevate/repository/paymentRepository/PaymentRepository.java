package com.scorm.elevate.repository.paymentRepository;

import com.scorm.elevate.entity.payment.Payment;
import com.scorm.elevate.enums.PaymentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface PaymentRepository extends JpaRepository<Payment, UUID> {


		Optional<Payment> findByStripePaymentIntentId(String stripePaymentIntentId);
		

		Optional<Payment> findByStripeSessionId(String stripeSessionId);
		

		Page<Payment> findByStudent_IdOrderByCreatedAtDesc(UUID studentId, Pageable pageable);
		
		List<Payment> findByStudent_IdAndStatus(UUID studentId, PaymentStatus status);
		
		Optional<Payment> findFirstByStudent_IdAndStatusOrderByCreatedAtDesc(
				UUID studentId, PaymentStatus status);
		
		@Query("""
		            SELECT COUNT(p) > 0 FROM Payment p
		            JOIN p.student s
		            WHERE s.id        = :studentId
		              AND p.status    = com.scorm.elevate.enums.PaymentStatus.SUCCEEDED
		              AND EXISTS (
		                  SELECT ci FROM CartItem ci
		                  WHERE ci.cart.student.id = :studentId
		                    AND ci.course.id       = :courseId
		              )
		            """)
		boolean hasStudentPaidForCourse(@Param("studentId") UUID studentId,
		                                @Param("courseId")   UUID courseId);
		
		Page<Payment> findByStatusOrderByCreatedAtDesc(PaymentStatus status, Pageable pageable);
		
		List<Payment> findByCreatedAtBetween(Instant from, Instant to);
		
		List<Payment> findByStatusAndCreatedAtBetween(PaymentStatus status,
		                                              Instant from,
		                                              Instant to
		);
		

		@Query("SELECT COALESCE(SUM(p.amount), 0) FROM Payment p WHERE p.status = 'SUCCEEDED'")
		BigDecimal sumSucceededPayments();
		
		@Query("""
		            SELECT COALESCE(SUM(p.amount), 0) FROM Payment p
		            WHERE p.status     = com.scorm.elevate.enums.PaymentStatus.SUCCEEDED
		              AND p.createdAt >= :from
		              AND p.createdAt <= :to
		            """)
		BigDecimal sumSucceededPaymentsBetween(@Param("from") Instant from,
		                                       @Param("to")   Instant to);
		
		@Query("SELECT p.status, COUNT(p) FROM Payment p GROUP BY p.status")
		List<Object[]> countGroupedByStatus();
		
		@Modifying
		@Query("""
		            UPDATE Payment p SET p.status = com.scorm.elevate.enums.PaymentStatus.CANCELLED
		            WHERE p.status    = com.scorm.elevate.enums.PaymentStatus.PENDING
		              AND p.createdAt < :cutoff
		            """)
		int cancelStalePendingPayments(@Param("cutoff") Instant cutoff);
}