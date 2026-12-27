package com.gachibook.category;

import com.gachibook.audit.action.ActionRecorder;
import com.gachibook.audit.action.AuditAction;
import com.gachibook.audit.action.AuditChanges;
import com.gachibook.audit.action.AuditTarget;
import com.gachibook.audit.action.AuditValues;
import com.gachibook.category.AdminCategoryList.AdminCategory;
import com.gachibook.common.export.ValueName;
import com.gachibook.common.persistence.ConstraintViolations;
import com.gachibook.common.persistence.OrderChange;
import com.gachibook.common.persistence.VersionCheck;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.program.CategoryUsage;
import com.gachibook.program.CategoryUsage.Count;
import java.util.List;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

// 작업 기록을 같은 트랜잭션에 남기도록 변경은 공개 메서드에서만 함 (003 research R7, 012 FR-006)
@Service
@Transactional
public class CategoryService {

    private static final String NAME_UNIQUE = "category_name_unique";

    private final CategoryRepository categories;
    private final CategoryUsage usage;
    private final ActionRecorder audit;

    public CategoryService(CategoryRepository categories, CategoryUsage usage, ActionRecorder audit) {
        this.categories = categories;
        this.usage = usage;
        this.audit = audit;
    }

    /** 손님에게 보이는 카테고리 조회. 숨긴 것은 뺀다 (003 FR-001) */
    @Transactional(readOnly = true)
    public PublicCategoryList getVisible() {
        return PublicCategoryList.from(categories.findAllByHiddenFalseOrderByDisplayOrderAscIdAsc());
    }

    /** 숨긴 것을 포함한 전체 조회 */
    @Transactional(readOnly = true)
    public AdminCategoryList getAll() {
        return AdminCategoryList.from(categories.findAllByOrderByDisplayOrderAscIdAsc(), usage.countAll());
    }

    /** 맨 뒤에 추가 */
    public AdminCategory create(CategoryCreateForm form, long operatorId) {
        if (categories.existsByNameIgnoreCase(form.name())) {
            throw nameDuplicated();
        }
        Category category = new Category(form.name(), form.icon(), categories.findLastDisplayOrder() + 1);
        saveName(category);
        audit.record(operatorId, AuditAction.CATEGORY_CREATED, target(category),
                AuditChanges.created(valuesOf(category)));
        return AdminCategory.from(category, Count.NONE);
    }

    /** 이름, 아이콘, 숨김 수정 */
    public AdminCategory update(long id, CategoryUpdateForm form, long operatorId) {
        Category category = find(id, form.version());
        if (categories.existsByNameIgnoreCaseAndIdNot(form.name(), id)) {
            throw nameDuplicated();
        }
        AuditValues before = valuesOf(category);
        category.change(form.name(), form.icon(), form.hidden());
        saveName(category);
        audit.record(operatorId, AuditAction.CATEGORY_UPDATED, target(category),
                AuditChanges.between(before, valuesOf(category)));
        return AdminCategory.from(category, usage.countAll().getOrDefault(id, Count.NONE));
    }

    /** 전체 순서 바꾸기 */
    public AdminCategoryList reorder(OrderChange change, long operatorId) {
        List<Category> current = categories.findAllByOrderByDisplayOrderAscIdAsc();
        List<Category> arranged = change.arrange(current);
        for (int i = 0; i < arranged.size(); i++) {
            arranged.get(i).moveTo(i + 1);
        }
        // 응답에 올라간 버전을 담기 위해 먼저 저장
        categories.flush();
        audit.record(operatorId, AuditAction.CATEGORY_REORDERED, AuditTarget.all(),
                AuditChanges.reordered(names(current), names(arranged)));
        return AdminCategoryList.from(arranged, usage.countAll());
    }

    /** 삭제. 프로그램이 쓰고 있으면 거절한다 (003 FR-001) */
    public void delete(long id, long version, long operatorId) {
        // 세는 사이에 쓰기 시작하는 프로그램이 없게 잠금 (006 research R10)
        Category category = categories.findForUpdate(id)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        if (usage.isUsed(id)) {
            throw new BusinessException(ErrorCode.CATEGORY_IN_USE);
        }
        VersionCheck.requireSame(category, version);
        categories.delete(category);
        audit.record(operatorId, AuditAction.CATEGORY_DELETED, target(category),
                AuditChanges.deleted(valuesOf(category)));
    }

    private static AuditTarget target(Category category) {
        return AuditTarget.of(category.getId(), category.getName());
    }

    private static AuditValues valuesOf(Category category) {
        return new AuditValues().add("이름", category.getName()).add("아이콘", ValueName.ofIcon(category.getIcon()))
                .add("숨김", category.isHidden());
    }

    private static List<String> names(List<Category> categories) {
        return categories.stream().map(Category::getName).toList();
    }

    private Category find(long id, long version) {
        Category category = categories.findById(id).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
        VersionCheck.requireSame(category, version);
        return category;
    }

    // 003 FR-001: 앞의 이름 확인과 저장 사이에 같은 이름이 먼저 저장된 경우도 같은 오류로 응답
    private void saveName(Category category) {
        try {
            categories.saveAndFlush(category);
        } catch (DataIntegrityViolationException e) {
            throw ConstraintViolations.isViolationOf(e, NAME_UNIQUE) ? nameDuplicated() : e;
        }
    }

    private static BusinessException nameDuplicated() {
        return new BusinessException(ErrorCode.CATEGORY_NAME_DUPLICATED);
    }
}
