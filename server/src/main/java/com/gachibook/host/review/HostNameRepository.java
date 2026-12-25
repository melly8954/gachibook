package com.gachibook.host.review;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

interface HostNameRepository extends JpaRepository<HostName, String> {

    @Modifying
    @Query("delete from HostName n where n.nameKey = :nameKey and n.memberId = :memberId")
    void deleteOwned(String nameKey, long memberId);

    @Modifying
    @Query("delete from HostName n where n.memberId = :memberId")
    void deleteByMemberId(long memberId);
}
