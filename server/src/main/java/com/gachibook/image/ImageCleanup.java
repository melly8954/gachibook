package com.gachibook.image;

import com.gachibook.home.banner.BannerRepository;
import com.gachibook.host.profile.HostRepository;
import com.gachibook.notice.NoticeRepository;
import com.gachibook.program.ProgramRepository;
import java.util.Optional;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** 쓰지 않는 사진 한 장의 삭제 (005 research R9, 006 research R8, 010 research R5) */
@Component
public class ImageCleanup {

    private final StoredImageRepository images;
    private final HostRepository hosts;
    private final ProgramRepository programs;
    private final NoticeRepository notices;
    private final BannerRepository banners;
    private final ImageFiles files;

    public ImageCleanup(StoredImageRepository images, HostRepository hosts, ProgramRepository programs,
            NoticeRepository notices, BannerRepository banners, ImageFiles files) {
        this.images = images;
        this.hosts = hosts;
        this.programs = programs;
        this.notices = notices;
        this.banners = banners;
        this.files = files;
    }

    /** 행과 파일 삭제. 그 사이에 붙었거나 이미 지웠으면 아무것도 하지 않는다 */
    @Transactional
    public void delete(long imageId) {
        Optional<StoredImage> image = images.findForDelete(imageId);
        // 잠금을 기다리는 동안 붙었을 수 있어 잠근 뒤에 다시 확인
        if (image.isEmpty() || isUsed(image.get())) {
            return;
        }
        images.delete(image.get());
        // 파일은 되돌릴 수 없으므로 DB가 삭제를 받아들인 뒤에 지움. 파일을 지우지 못하면 행도 되돌려 다음 번에 다시 함
        images.flush();
        files.delete(image.get());
    }

    private boolean isUsed(StoredImage image) {
        return switch (image.getPurpose()) {
            case PROFILE -> hosts.existsByProfileImageId(image.getId());
            case PROGRAM -> programs.existsByImageId(image.getId());
            case NOTICE -> notices.existsByImageId(image.getId());
            case BANNER -> banners.existsByImageId(image.getId());
        };
    }
}
