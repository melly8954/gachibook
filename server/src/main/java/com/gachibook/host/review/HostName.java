package com.gachibook.host.review;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PostLoad;
import jakarta.persistence.PostPersist;
import jakarta.persistence.Transient;
import org.springframework.data.domain.Persistable;

/** 쓰고 있거나 심사 중인 활동명 (005 data-model 4장). 한 회원이 최대 두 개를 가진다 */
@Entity
class HostName implements Persistable<String> {

    static final String KEY_UNIQUE = "host_name_pkey";

    @Id
    @Column(length = 60)
    private String nameKey;

    @Column(nullable = false, updatable = false)
    private long memberId;

    // 알려 주지 않으면 저장할 때 먼저 조회해, 그사이 다른 회원이 등록한 이름을 덮어쓸 수 있음
    @Transient
    private boolean stored;

    protected HostName() {
    }

    HostName(String nameKey, long memberId) {
        this.nameKey = nameKey;
        this.memberId = memberId;
    }

    @PostLoad
    @PostPersist
    void markStored() {
        this.stored = true;
    }

    @Override
    public boolean isNew() {
        return !stored;
    }

    @Override
    public String getId() {
        return nameKey;
    }

    long getMemberId() {
        return memberId;
    }
}
