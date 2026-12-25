package com.gachibook.host.profile;

import com.gachibook.common.persistence.VersionCheck;
import com.gachibook.common.response.ApiError;
import com.gachibook.common.response.BusinessException;
import com.gachibook.common.response.ErrorCode;
import com.gachibook.common.security.PrincipalType;
import com.gachibook.host.profile.HostProfileView.NameRequest;
import com.gachibook.host.review.HostReviewRepository;
import com.gachibook.host.review.ReviewStatus;
import com.gachibook.host.review.ReviewType;
import com.gachibook.image.ImagePurpose;
import com.gachibook.image.StoredImageRepository;
import com.gachibook.image.UploadedImages;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 호스트의 프로필 조회와 수정 (005 FR-005). 정지 중에도 쓸 수 있다(research R6) */
@Service
@Transactional
public class HostProfileService {

    private final HostRepository hosts;
    private final HostReviewRepository reviews;
    private final StoredImageRepository images;
    private final UploadedImages imageViews;

    public HostProfileService(HostRepository hosts, HostReviewRepository reviews, StoredImageRepository images,
            UploadedImages imageViews) {
        this.hosts = hosts;
        this.reviews = reviews;
        this.images = images;
        this.imageViews = imageViews;
    }

    /** 프로필 조회 */
    @Transactional(readOnly = true)
    public HostProfileView get(long memberId) {
        // 권한을 확인한 뒤 이 조회 전에 그만둔 경우도 호스트가 아닌 것으로 답함
        return toView(hosts.findByMemberId(memberId).filter(Host::isWorking)
                .orElseThrow(() -> new BusinessException(ErrorCode.FORBIDDEN)));
    }

    /** 프로필 수정. 활동명은 바꾸지 않는다 */
    public HostProfileView update(long memberId, HostProfileForm form) {
        Host host = hosts.findForUpdate(memberId).filter(Host::isWorking)
                .orElseThrow(() -> new BusinessException(ErrorCode.FORBIDDEN));
        VersionCheck.requireSame(host, form.version());
        if (form.profileImageId() != null) {
            requireOwnProfileImage(memberId, form.profileImageId());
        }
        host.changeProfile(form.toInfo(host.getInfo().getActivityName()), form.profileImageId());
        // 응답에 저장한 뒤의 버전을 담기 위해 먼저 반영
        hosts.flush();
        return toView(host);
    }

    private void requireOwnProfileImage(long memberId, long imageId) {
        images.findForAttach(imageId)
                .filter(image -> image.getPurpose() == ImagePurpose.PROFILE
                        && image.getUploaderType() == PrincipalType.MEMBER && image.getUploaderId() == memberId)
                .orElseThrow(() -> BusinessException.invalidFields(List.of(new ApiError.FieldError("profileImageId",
                        "쓸 수 없는 사진이에요. 사진을 다시 올려 주세요."))));
    }

    private HostProfileView toView(Host host) {
        NameRequest nameRequest = reviews
                .findFirstByMemberIdAndTypeOrderByIdDesc(host.getMemberId(), ReviewType.NAME_CHANGE)
                .filter(review -> review.getStatus() != ReviewStatus.APPROVED).map(NameRequest::from).orElse(null);
        return HostProfileView.of(host, imageViews.find(host.getProfileImageId()), nameRequest);
    }
}
