package com.gachibook.notice;

import com.gachibook.common.response.ApiError;
import com.gachibook.common.response.BusinessException;
import com.gachibook.image.ImagePurpose;
import com.gachibook.image.ImageSize;
import com.gachibook.image.StoredImage;
import com.gachibook.image.StoredImageRepository;
import com.gachibook.image.UploadedImage;
import com.gachibook.image.UploadedImages;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/** 공지 본문에 넣은 사진 (010 research R6) */
@Component
class NoticeImages {

    private static final int MAX_IMAGES = 10;

    // 마크다운을 해석하지 않고 이 표기만 찾음. packages/shared의 화면 코드와 같은 규칙이어야 함
    private static final Pattern IMAGE = Pattern.compile("]\\(image:([0-9]+)");

    // long으로 읽을 수 있는 자릿수. 더 길면 있을 수 없는 번호다
    private static final int MAX_DIGITS = 18;

    private final StoredImageRepository images;
    private final UploadedImages views;

    NoticeImages(StoredImageRepository images, UploadedImages views) {
        this.images = images;
        this.views = views;
    }

    /** 본문에 있는 사진을 모두 잠그고 번호를 돌려줌. 붙일 수 없는 사진이 있으면 거절한다 */
    @Transactional(propagation = Propagation.MANDATORY)
    public Set<Long> lockAttachable(String body) {
        // 두 저장이 서로 기다리지 않게 번호 순서로 잠금
        Set<Long> ids = new TreeSet<>();
        Matcher found = IMAGE.matcher(body);
        while (found.find()) {
            if (found.group(1).length() > MAX_DIGITS) {
                throw unattachable();
            }
            ids.add(Long.parseLong(found.group(1)));
        }
        if (ids.size() > MAX_IMAGES) {
            throw invalidBody("이미지는 " + MAX_IMAGES + "장까지 넣을 수 있습니다.");
        }
        for (long id : ids) {
            // 이 용도로는 운영자만 올릴 수 있어 올린 사람은 확인하지 않음 (010 research R5)
            if (images.findForAttach(id).filter(image -> image.getPurpose() == ImagePurpose.NOTICE).isEmpty()) {
                throw unattachable();
            }
        }
        return ids;
    }

    /** 응답에 담을 사진. 번호 순서다 */
    @Transactional(readOnly = true)
    public List<UploadedImage> find(Collection<Long> ids) {
        return images.findAllById(ids).stream().sorted(Comparator.comparing(StoredImage::getId))
                .map(image -> views.toView(image, ImageSize.LARGE)).toList();
    }

    private static BusinessException unattachable() {
        return invalidBody("본문에 쓸 수 없는 이미지가 있습니다. 이미지를 다시 넣어 주세요.");
    }

    private static BusinessException invalidBody(String message) {
        return BusinessException.invalidFields(List.of(new ApiError.FieldError("body", message)));
    }
}
