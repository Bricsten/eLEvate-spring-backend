package com.scorm.elevate.mappers.cartMapper;

import com.scorm.elevate.dtos.cart.CartItemRequest;
import com.scorm.elevate.dtos.cart.CartItemResponse;
import com.scorm.elevate.entity.CartItem.CartItem;
import org.mapstruct.*;

@Mapper(
		componentModel = "spring",
		nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE,
		nullValueCheckStrategy = NullValueCheckStrategy.ALWAYS
)
public interface CartItemMapper {
	
	@Mapping(target = "courseId",        source = "course.id")
	@Mapping(target = "courseTitle",     source = "course.title")
	@Mapping(target = "courseThumbnail", source = "course.thumbnail")
	@Mapping(target = "priceSnapshot",   source = "priceSnapshot")
	CartItemResponse toResponse( CartItem cartItem);
	
	@Mapping(target = "id",            ignore = true)
	@Mapping(target = "cart",          ignore = true)
	@Mapping(target = "course",        ignore = true)
	@Mapping(target = "priceSnapshot", ignore = true)
	CartItem toEntity( CartItemRequest request);
}