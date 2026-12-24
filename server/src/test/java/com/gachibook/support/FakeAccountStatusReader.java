package com.gachibook.support;

import com.gachibook.common.security.AccountStatusReader;
import com.gachibook.common.security.PrincipalType;
import com.gachibook.common.security.Role;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;

/** 가짜 계정 상태. 001의 권한 규칙을 계정 표와 관계없이 확인한다 */
public class FakeAccountStatusReader implements AccountStatusReader {

    public enum HostStatus {
        NONE,
        ACTIVE,
        SUSPENDED,
        LEFT
    }

    private final PrincipalType principalType;
    private final Map<Long, Set<Role>> accounts = new ConcurrentHashMap<>();

    private FakeAccountStatusReader(PrincipalType principalType) {
        this.principalType = principalType;
    }

    // 운영자용은 실제 구현이 있어 ApiTestBase가 바꿔 끼움
    static FakeAccountStatusReader forOperators() {
        return new FakeAccountStatusReader(PrincipalType.OPERATOR);
    }

    @Override
    public PrincipalType principalType() {
        return principalType;
    }

    @Override
    public Optional<Set<Role>> readRoles(long id) {
        return Optional.ofNullable(accounts.get(id));
    }

    public void put(long id, Role... roles) {
        accounts.put(id, Set.of(roles));
    }

    // data-model 1장: 활동 중이거나 정지된 호스트만 HOST 역할을 가짐
    public void putMember(long id, HostStatus hostStatus) {
        boolean host = hostStatus == HostStatus.ACTIVE || hostStatus == HostStatus.SUSPENDED;
        accounts.put(id, host ? Set.of(Role.CUSTOMER, Role.HOST) : Set.of(Role.CUSTOMER));
    }

    public void remove(long id) {
        accounts.remove(id);
    }

    public void clear() {
        accounts.clear();
    }

    @TestConfiguration(proxyBeanMethods = false)
    public static class Config {

        @Bean
        FakeAccountStatusReader members() {
            return new FakeAccountStatusReader(PrincipalType.MEMBER);
        }
    }
}
