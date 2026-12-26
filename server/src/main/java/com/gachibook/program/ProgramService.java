package com.gachibook.program;

import com.gachibook.category.Category;
import com.gachibook.category.CategoryRepository;
import com.gachibook.common.address.AddressSearch;
import com.gachibook.common.persistence.VersionCheck;
import com.gachibook.common.response.ApiError.FieldError;
import com.gachibook.common.response.BusinessException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * 프로그램의 등록과 수정 (006 FR-001~FR-003, research R2)
 *
 * <p>주소는 외부 서비스로 확인하므로 트랜잭션과 잠금 밖에서 먼저 찾고, 저장은 트랜잭션 하나에서 한다(006 research R7).
 */
@Service
public class ProgramService {

    private final ProgramRepository programs;
    private final CategoryRepository categories;
    private final ProgramLock lock;
    private final ProgramImages images;
    private final ProgramQuery query;
    private final AddressSearch addresses;
    private final TransactionTemplate transaction;

    public ProgramService(ProgramRepository programs, CategoryRepository categories, ProgramLock lock,
            ProgramImages images, ProgramQuery query, AddressSearch addresses, TransactionTemplate transaction) {
        this.programs = programs;
        this.categories = categories;
        this.lock = lock;
        this.images = images;
        this.query = query;
        this.addresses = addresses;
        this.transaction = transaction;
    }

    /** 작성 중 프로그램 등록 */
    public ProgramDetail create(long memberId, ProgramForm form) {
        ProgramPlace place = null;
        if (form.roadAddress() != null) {
            transaction.executeWithoutResult(status -> lock.requireActiveHost(memberId));
            place = findPlace(form.roadAddress());
        }
        ProgramPlace found = place;
        return transaction.execute(status -> {
            lock.lockActiveHost(memberId);
            List<FieldError> errors = new ArrayList<>();
            checkCategory(errors, lockCategory(form.categoryId()), form.categoryId(), null);
            checkImages(errors, memberId, form.imageIds());
            rejectIfAny(errors);
            Program program = programs.saveAndFlush(
                    new Program(memberId, form.toNewContent(), found, form.imageIds()));
            return query.toDetail(program);
        });
    }

    /** 내용 전체의 수정. 정지 중에도 할 수 있다 */
    public ProgramDetail update(long memberId, long id, ProgramForm form) {
        if (form.version() == null) {
            throw BusinessException.invalidFields(
                    List.of(new FieldError("version", "화면에서 본 버전이 필요해요.")));
        }
        boolean moved = transaction.execute(status -> {
            Program program = lock.findOwned(memberId, id);
            VersionCheck.requireSame(program, form.version());
            return !Objects.equals(roadAddressOf(program), form.roadAddress());
        });
        ProgramPlace found = moved && form.roadAddress() != null ? findPlace(form.roadAddress()) : null;
        return transaction.execute(status -> {
            Optional<Category> category = lockCategory(form.categoryId());
            Program program = lock.lockOwned(memberId, id);
            // 앞의 확인과 버전이 같으므로 주소가 바뀌었는지의 판단도 그대로임
            VersionCheck.requireSame(program, form.version());
            ProgramPlace place = moved ? found : program.getPlace();
            ProgramContent content = form.toContent();
            List<FieldError> errors = new ArrayList<>();
            // 006 FR-005: 한 번 공개한 프로그램은 비공개일 때도 필수 항목을 비울 수 없음
            if (program.wasPublished()) {
                errors.addAll(ProgramRequirements.missing(content, place, form.imageIds()));
            }
            checkCategory(errors, category, form.categoryId(), program.getContent().getCategoryId());
            checkImages(errors, memberId, form.imageIds());
            rejectIfAny(errors);
            program.write(content, place, form.imageIds());
            programs.flush();
            return query.toDetail(program);
        });
    }

    private static String roadAddressOf(Program program) {
        return program.getPlace() == null ? null : program.getPlace().getRoadAddress();
    }

    private ProgramPlace findPlace(String roadAddress) {
        return addresses.find(roadAddress).map(ProgramPlace::new)
                .orElseThrow(() -> BusinessException.invalidFields(
                        List.of(new FieldError("roadAddress", "찾을 수 없는 주소예요. 주소를 다시 검색해 골라 주세요."))));
    }

    // 확인한 카테고리가 저장하기 전에 지워지지 않게 함 (006 research R10)
    private Optional<Category> lockCategory(Long categoryId) {
        return categoryId == null ? Optional.empty() : categories.findForShare(categoryId);
    }

    // 003 FR-001: 숨긴 카테고리는 새로 고를 수 없지만 이미 쓰는 프로그램은 그대로 둘 수 있음
    private static void checkCategory(List<FieldError> errors, Optional<Category> category, Long wanted, Long current) {
        if (wanted != null && !wanted.equals(current) && category.filter(found -> !found.isHidden()).isEmpty()) {
            errors.add(new FieldError("categoryId", "고를 수 없는 카테고리예요. 다른 카테고리를 골라 주세요."));
        }
    }

    private void checkImages(List<FieldError> errors, long memberId, List<Long> imageIds) {
        if (!images.lockAttachable(memberId, imageIds)) {
            errors.add(new FieldError("imageIds", "쓸 수 없는 사진이 있어요. 사진을 다시 올려 주세요."));
        }
    }

    private static void rejectIfAny(List<FieldError> errors) {
        if (!errors.isEmpty()) {
            throw BusinessException.invalidFields(errors);
        }
    }
}
