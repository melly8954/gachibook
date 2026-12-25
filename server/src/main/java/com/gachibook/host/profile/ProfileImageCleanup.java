package com.gachibook.host.profile;

import com.gachibook.common.storage.FileStorage;
import com.gachibook.image.StoredImage;
import com.gachibook.image.StoredImageRepository;
import java.util.Optional;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 쓰지 않는 프로필 사진 한 장의 삭제 (005 research R9) */
@Component
public class ProfileImageCleanup {

    private final StoredImageRepository images;
    private final HostRepository hosts;
    private final FileStorage storage;

    public ProfileImageCleanup(StoredImageRepository images, HostRepository hosts, FileStorage storage) {
        this.images = images;
        this.hosts = hosts;
        this.storage = storage;
    }

    /** 행과 파일 삭제. 그 사이에 프로필에 붙었거나 이미 지웠으면 아무것도 하지 않는다 */
    @Transactional
    public void delete(long imageId) {
        Optional<StoredImage> image = images.findForDelete(imageId);
        // 잠금을 기다리는 동안 붙었을 수 있어 잠근 뒤에 다시 확인
        if (image.isEmpty() || hosts.existsByProfileImageId(imageId)) {
            return;
        }
        images.delete(image.get());
        // 파일은 되돌릴 수 없으므로 DB가 삭제를 받아들인 뒤에 지움. 파일을 지우지 못하면 행도 되돌려 다음 번에 다시 함
        images.flush();
        storage.delete(image.get().getStorageKey());
    }
}
