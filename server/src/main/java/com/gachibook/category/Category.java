package com.gachibook.category;

import com.gachibook.common.persistence.MutableEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;

/** 카테고리 (003 data-model 1장) */
@Entity
public class Category extends MutableEntity {

    static final int NAME_MAX_LENGTH = 20;

    @Column(nullable = false, length = NAME_MAX_LENGTH)
    private String name;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private CategoryIcon icon;

    @Column(nullable = false)
    private int displayOrder;

    @Column(nullable = false)
    private boolean hidden;

    protected Category() {
    }

    Category(String name, CategoryIcon icon, int displayOrder) {
        this.name = name;
        this.icon = icon;
        this.displayOrder = displayOrder;
    }

    void change(String name, CategoryIcon icon, boolean hidden) {
        this.name = name;
        this.icon = icon;
        this.hidden = hidden;
    }

    void moveTo(int displayOrder) {
        this.displayOrder = displayOrder;
    }

    public String getName() {
        return name;
    }

    public CategoryIcon getIcon() {
        return icon;
    }

    public boolean isHidden() {
        return hidden;
    }
}
