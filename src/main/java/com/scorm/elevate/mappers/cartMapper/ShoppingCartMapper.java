package com.scorm.elevate.mappers.cartMapper;

import com.scorm.elevate.dtos.cart.ShoppingCartRequest;
import com.scorm.elevate.dtos.cart.ShoppingCartResponse;
import com.scorm.elevate.entity.shoppingCart.ShoppingCart;
import org.mapstruct.*;

@Mapper(
		componentModel = "spring",
		uses = CartItemMapper.class,
		nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE,
		nullValueCheckStrategy = NullValueCheckStrategy.ALWAYS
)
public interface ShoppingCartMapper {
	
	@Mapping(target = "studentId",   source = "student.id")
	@Mapping(target = "studentName", expression = "java(cart.getStudent().getFirstName() + \" \" + cart.getStudent().getLastName())")
	@Mapping(target = "items",       source = "items")
	@Mapping(target = "totalPrice",  expression = "java(cart.getTotalPrice())")
	@Mapping(target = "itemCount",   expression = "java(cart.getItems().size())")
	ShoppingCartResponse toResponse( ShoppingCart cart);
	
	@Mapping(target = "id",        ignore = true)
	@Mapping(target = "student",   ignore = true)
	@Mapping(target = "items",     ignore = true)
	@Mapping(target = "createdAt", ignore = true)
	@Mapping(target = "updatedAt", ignore = true)
	ShoppingCart toEntity( ShoppingCartRequest request);
	
	@BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
	@Mapping(target = "id",        ignore = true)
	@Mapping(target = "student",   ignore = true)
	@Mapping(target = "items",     ignore = true)
	@Mapping(target = "createdAt", ignore = true)
	@Mapping(target = "updatedAt", ignore = true)
	void partialUpdate(ShoppingCartRequest request, @MappingTarget ShoppingCart cart);
}