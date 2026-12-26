package com.gachibook.program;

import com.gachibook.common.security.PrincipalType;
import com.gachibook.image.ImagePurpose;
import com.gachibook.image.StoredImage;
import com.gachibook.image.StoredImageRepository;
import java.util.List;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** 프로그램에 붙이는 사진의 잠금과 확인 (006 research R8) */
@Component
@Transactional(propagation = Propagation.MANDATORY)
class ProgramImages {

    private final StoredImageRepository images;

    ProgramImages(StoredImageRepository images) {
        this.images = images;
    }

    /** 사진을 모두 잠그고, 회원이 올린 프로그램 사진뿐인지 확인. 정리 작업이 붙이는 중인 사진을 지우지 않는다 */
    boolean lockAttachable(long memberId, List<Long> imageIds) {
        // 두 저장이 서로 기다리지 않게 번호 순서로 잠금
        return imageIds.stream().sorted()
                .map(id -> images.findForAttach(id).filter(image -> isAttachable(image, memberId)).isPresent())
                .reduce(true, Boolean::logicalAnd);
    }

    private static boolean isAttachable(StoredImage image, long memberId) {
        return image.getPurpose() == ImagePurpose.PROGRAM && image.getUploaderType() == PrincipalType.MEMBER
                && image.getUploaderId() == memberId;
    }
}
