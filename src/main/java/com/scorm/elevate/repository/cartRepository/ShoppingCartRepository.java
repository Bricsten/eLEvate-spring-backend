package com.scorm.elevate.repository.cartRepository;

import com.scorm.elevate.entity.shoppingCart.ShoppingCart;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface ShoppingCartRepository extends JpaRepository< ShoppingCart, UUID> {
	
		Optional<ShoppingCart> findByStudent_Id(UUID studentId);
		
		@Query("""
		            SELECT DISTINCT sc FROM ShoppingCart sc
		            LEFT JOIN FETCH sc.items ci
		            LEFT JOIN FETCH ci.course
		            WHERE sc.student.id = :studentId
		            """)
		Optional<ShoppingCart> findByStudentIdWithItems(@Param("studentId") UUID studentId);

		@Query("""
		        SELECT DISTINCT sc FROM ShoppingCart sc
		        LEFT JOIN FETCH sc.items ci
		        LEFT JOIN FETCH ci.course
		        WHERE sc.id = :cartId
		        """)
		Optional<ShoppingCart> findByIdWithItems(@Param("cartId") UUID cartId);
		
}