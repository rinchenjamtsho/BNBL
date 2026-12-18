package com.pms.system.user.mapper;

import java.util.List;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import com.pms.system.menu.dto.MenuFrmBean;
import com.pms.system.menu.entity.Menu;

@Mapper(componentModel = "spring")
public interface MenuFrmBeanMapper {

	//entity to frmbean
		@Mapping(target = "icon", ignore = true)
		@Mapping(target = "active", ignore = true)
		@Mapping(target = "parent", ignore = true)
		@Mapping(target = "children", ignore = true)
		Menu toEntity(MenuFrmBean frmbean);
		
		//frmbean to entity
	    @Mapping(target = "parentId", source = "parent.id")
	    @Mapping(target = "parentName", source = "parent.menuName")
		MenuFrmBean toFrmBean(Menu entity);
		
	    default List<MenuFrmBean> toFrmBean(List<Menu> entities) {
	        if (entities == null) return null;
	        return entities.stream()
	                       .map(this::toFrmBean) // calls single-element mapping
	                       .toList();
	    }

	    default List<Menu> toEntity(List<MenuFrmBean> frmBeans) {
	        if (frmBeans == null) return null;
	        return frmBeans.stream()
	                       .map(this::toEntity)
	                       .toList();
	    }
}
