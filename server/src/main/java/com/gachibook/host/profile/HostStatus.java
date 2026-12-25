package com.gachibook.host.profile;

/** 호스트의 상태 (005 data-model 2장). 활동 중과 정지만 HOST 역할을 가진다 */
public enum HostStatus {

    ACTIVE,
    SUSPENDED,
    /** 그만둠 */
    RESIGNED
}
