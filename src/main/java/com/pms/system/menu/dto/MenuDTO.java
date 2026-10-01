package com.pms.system.menu.dto;

import java.util.ArrayList;
import java.util.List;

public class MenuDTO {

    private Long id;
    private String menuName;
    private String displayName;
    private String menuUrl;
    private String icon;
    private Integer displayOrder;
    private Boolean active;
    private Integer count;
    
    private List<MenuDTO> children = new ArrayList<>();
    
    private Long parentId;
    
    public MenuDTO() {}

    public MenuDTO(Long id, String menuName, String menuUrl) {
        this.id = id;
        this.menuName = menuName;
        this.menuUrl = menuUrl;
        this.children = new ArrayList<>();
    }
    public MenuDTO(Long id, String menuName, String menuUrl, String icon, Integer displayOrder) {
        this.id = id;
        this.menuName = menuName;
        this.menuUrl = menuUrl;
        this.icon = icon;
        this.displayOrder = displayOrder;
        this.children = new ArrayList<>();
    }

	public Long getId() {
		return id;
	}

	public void setId(Long id) {
		this.id = id;
	}

	public String getMenuName() {
		return menuName;
	}

	public void setMenuName(String menuName) {
		this.menuName = menuName;
	}

	public String getDisplayName() {
		return displayName;
	}

	public void setDisplayName(String displayName) {
		this.displayName = displayName;
	}

	public String getMenuUrl() {
		return menuUrl;
	}

	public void setMenuUrl(String menuUrl) {
		this.menuUrl = menuUrl;
	}

	public String getIcon() {
		return icon;
	}

	public void setIcon(String icon) {
		this.icon = icon;
	}

	public Integer getDisplayOrder() {
		return displayOrder;
	}

	public void setDisplayOrder(Integer displayOrder) {
		this.displayOrder = displayOrder;
	}

	public Boolean getActive() {
		return active;
	}

	public void setActive(Boolean active) {
		this.active = active;
	}

	public List<MenuDTO> getChildren() {
		return children;
	}

	public void setChildren(List<MenuDTO> children) {
		this.children = children;
	}

	public Long getParentId() {
		return parentId;
	}

	public void setParentId(Long parentId) {
		this.parentId = parentId;
	}

	public Integer getCount() {
		return count;
	}

	public void setCount(Integer value) {
		this.count = value;
	}

   
}