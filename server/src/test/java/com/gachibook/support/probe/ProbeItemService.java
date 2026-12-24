package com.gachibook.support.probe;

import com.gachibook.common.paging.CursorResponse;
import com.gachibook.common.paging.PageQuery;
import com.gachibook.common.paging.PageResponse;
import com.gachibook.common.persistence.VersionCheck;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Set;
import org.springframework.boot.test.context.TestComponent;
import org.springframework.data.domain.Sort;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

/** 각 spec의 서비스가 공통 도구를 쓰는 모습을 흉내 낸 시험용 서비스 */
@TestComponent
@Transactional
public class ProbeItemService {

    private static final int GUEST_PAGE_SIZE = 10;

    private final ProbeItemRepository items;
    private final EntityManager entityManager;
    private final TransactionTemplate otherUser;

    public ProbeItemService(ProbeItemRepository items, EntityManager entityManager,
            PlatformTransactionManager transactions) {
        this.items = items;
        this.entityManager = entityManager;
        this.otherUser = new TransactionTemplate(transactions);
        this.otherUser.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
    }

    public void edit(long id, long version, String title) {
        ProbeItem item = find(id);
        VersionCheck.requireSame(item, version);
        item.rename(title);
    }

    /** 버전 비교를 통과한 뒤 저장하기 전에 다른 사용자가 먼저 저장한 상황 */
    public void editOverlapped(long id, long version, String title, boolean flush) {
        ProbeItem item = find(id);
        VersionCheck.requireSame(item, version);
        otherUser.executeWithoutResult(status -> find(id).rename("먼저"));
        item.rename(title);
        if (flush) {
            // 리포지토리를 거치지 않으면 Spring 예외로 바뀌지 않은 JPA 예외가 그대로 나온다
            entityManager.flush();
        }
    }

    public void approve(long id) {
        find(id).approve();
    }

    public void delete(long id) {
        items.delete(find(id));
    }

    @Transactional(readOnly = true)
    public PageResponse<String> adminList(PageQuery query) {
        var pageable = query.toPageable(Set.of("createdAt", "title"), Sort.by("createdAt").descending());
        return PageResponse.from(items.findAll(pageable).map(ProbeItem::getTitle));
    }

    @Transactional(readOnly = true)
    public CursorResponse<String> guestList(Long cursor) {
        List<ProbeItem> found = items.findTop11ByIdLessThanOrderByIdDesc(cursor == null ? Long.MAX_VALUE : cursor);
        List<ProbeItem> page = found.stream().limit(GUEST_PAGE_SIZE).toList();
        String nextCursor = found.size() > GUEST_PAGE_SIZE ? page.getLast().getId().toString() : null;
        List<String> titles = page.stream().map(ProbeItem::getTitle).toList();
        return cursor == null
                ? CursorResponse.first(titles, nextCursor, items.count())
                : CursorResponse.next(titles, nextCursor);
    }

    private ProbeItem find(long id) {
        return items.findById(id).orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND));
    }
}
