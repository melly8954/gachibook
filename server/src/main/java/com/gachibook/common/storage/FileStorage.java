package com.gachibook.common.storage;

/** 파일 저장소. 구현은 gachibook.storage.type 설정으로 고른다 (001 research R8) */
// TODO: S3 호환 저장소 구현 (tech-stack 7장)
public interface FileStorage {

    /**
     * 파일 저장
     *
     * @param key 저장소 안의 위치. 저장소를 바꿔도 같은 값을 쓴다
     */
    void save(String key, byte[] content, String contentType);

    /** 파일 삭제. 없는 파일이어도 성공이다. 지우다 실패한 일을 다시 할 때 이미 지워졌을 수 있다 */
    void delete(String key);

    /** 화면이 바로 열 수 있는 절대 주소 */
    String urlOf(String key);
}
