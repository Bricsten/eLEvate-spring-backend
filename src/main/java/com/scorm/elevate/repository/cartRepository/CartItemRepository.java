package com.scorm.elevate.repository.cartRepository;

import com.scorm.elevate.entity.CartItem.CartItem;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

@Repository
public interface CartItemRepository extends JpaRepository< CartItem, UUID> {
		
		boolean existsByCart_IdAndCourse_Id(UUID cartId, UUID courseId);
		
		long countByCart_Id(UUID cartId);
		
		@Query("SELECT COALESCE(SUM(ci.priceSnapshot), 0) FROM CartItem ci WHERE ci.cart.id = :cartId")
		BigDecimal sumPriceSnapshotByCartId(@Param("cartId") UUID cartId);
		
		@Modifying
		@Query("DELETE FROM CartItem ci WHERE ci.cart.id = :cartId AND ci.course.id = :courseId")
		void deleteByCart_IdAndCourse_Id(@Param("cartId") UUID cartId,
		                                 @Param("courseId") UUID courseId);
		
}