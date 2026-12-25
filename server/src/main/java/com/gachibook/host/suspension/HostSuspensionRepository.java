package com.gachibook.host.suspension;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface HostSuspensionRepository extends JpaRepository<HostSuspension, Long> {

    Optional<HostSuspension> findFirstByMemberIdAndActionOrderByIdDesc(long memberId, SuspensionAction action);

    @Modifying
    @Query("delete from HostSuspension s where s.memberId = :memberId")
    void deleteByMemberId(long memberId);
}
