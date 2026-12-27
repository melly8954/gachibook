package com.gachibook.program;

import com.gachibook.category.CategoryRepository;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 프로그램의 복제 (006 FR-011, research R9) */
@Service
@Transactional
public class ProgramCopy {

    private final ProgramRepository programs;
    private final CategoryRepository categories;
    private final ProgramLock lock;
    private final ProgramImages images;
    private final ProgramQuery query;

    public ProgramCopy(ProgramRepository programs, CategoryRepository categories, ProgramLock lock,
            ProgramImages images, ProgramQuery query) {
        this.programs = programs;
        this.categories = categories;
        this.lock = lock;
        this.images = images;
        this.query = query;
    }

    /** 같은 내용의 작성 중 프로그램 만들기. 숨긴 카테고리도 그대로 가져오고 사진은 원본과 함께 쓴다 */
    public ProgramDetail copy(long memberId, long id) {
        lock.requireOwned(memberId, id);
        lock.lockActiveHost(memberId);
        // 카테고리를 프로그램보다 먼저 잠그는 순서를 지키려고 미리 읽음
        Long categoryId = programs.findCategoryId(id).orElse(null);
        if (categoryId != null) {
            categories.findForShare(categoryId);
        }
        Program source = lock.lockOwned(memberId, id);
        // 011 research R3: 복제본으로 비공개를 피하지 못하게 함
        if (source.getOperatorHiddenReason() != null) {
            throw new BusinessException(ErrorCode.PROGRAM_OPERATOR_HIDDEN, "운영자가 비공개한 프로그램이라 복제할 수 없어요.",
                    Map.of("reason", source.getOperatorHiddenReason()));
        }
        if (!Objects.equals(source.getContent().getCategoryId(), categoryId)) {
            throw new BusinessException(ErrorCode.CONFLICT_MODIFIED);
        }
        List<Long> imageIds = source.getImageIds();
        images.lockAttachable(memberId, imageIds);
        Program copy = programs.saveAndFlush(
                new Program(memberId, source.getContent(), source.getPlace(), imageIds));
        return query.toDetail(copy);
    }
}
