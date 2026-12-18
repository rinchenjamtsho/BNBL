package com.pms.system.user.mapper;

import java.util.List;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.pms.system.user.dto.UserFormBean;
import com.pms.system.user.entity.User;


@Mapper(componentModel = "spring")
public interface UserFrmBeanMapper {

	// frmbean to entity
	@Mapping(target = "updateat", ignore = true)
	@Mapping(target = "userRoles", ignore = true)
	User toEntity(UserFormBean userFormBean);
	
	// entity to frmbean
	@Mapping(target = "confirmpwd", ignore = true)
	@Mapping(target = "updatedat", ignore = true)
	UserFormBean toFrmBean(User entity);
	
	
    default List<UserFormBean> toFrmBean(List<User> entities) {
        if (entities == null) return null;
        return entities.stream()
                       .map(this::toFrmBean) // calls single-element mapping
                       .toList();
    }

    default List<User> toEntity(List<UserFormBean> frmBeans) {
        if (frmBeans == null) return null;
        return frmBeans.stream()
                       .map(this::toEntity)
                       .toList();
    }
}
