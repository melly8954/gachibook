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
import com.gachibook.image.StoredImage;
import com.gachibook.image.StoredImageRepository;
import com.gachibook.image.UploadedImages;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 호스트의 프로필 조회와 수정 (005 FR-005). 정지 중에도 쓸 수 있다(research R6) */
@Service
@Transactional
public class HostProfileService {

    private static final String UNUSABLE_IMAGE = "쓸 수 없는 사진이에요. 사진을 다시 올려 주세요.";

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
        requireOwnImages(memberId, form.profileImageId(), form.spaceImageIds());
        host.changeProfile(form.toInfo(host.getInfo().getActivityName()), form.profileImageId(),
                form.spaceImageIds());
        // 응답에 저장한 뒤의 버전을 담기 위해 먼저 반영
        hosts.flush();
        return toView(host);
    }

    private void requireOwnImages(long memberId, Long profileImageId, List<Long> spaceImageIds) {
        // 두 저장이 서로 기다리지 않게 번호 순서로 잠금
        Set<Long> usable = Stream.concat(Stream.ofNullable(profileImageId), spaceImageIds.stream()).distinct().sorted()
                .filter(id -> images.findForAttach(id).filter(image -> isAttachable(image, memberId)).isPresent())
                .collect(Collectors.toSet());
        List<ApiError.FieldError> errors = new ArrayList<>();
        if (profileImageId != null && !usable.contains(profileImageId)) {
            errors.add(new ApiError.FieldError("profileImageId", UNUSABLE_IMAGE));
        }
        if (!usable.containsAll(spaceImageIds)) {
            errors.add(new ApiError.FieldError("spaceImageIds", UNUSABLE_IMAGE));
        } else if (Set.copyOf(spaceImageIds).size() < spaceImageIds.size()) {
            errors.add(new ApiError.FieldError("spaceImageIds", "같은 사진을 두 번 넣을 수 없어요."));
        }
        if (!errors.isEmpty()) {
            throw BusinessException.invalidFields(errors);
        }
    }

    private static boolean isAttachable(StoredImage image, long memberId) {
        return image.getPurpose() == ImagePurpose.PROFILE && image.getUploaderType() == PrincipalType.MEMBER
                && image.getUploaderId() == memberId;
    }

    private HostProfileView toView(Host host) {
        NameRequest nameRequest = reviews
                .findFirstByMemberIdAndTypeOrderByIdDesc(host.getMemberId(), ReviewType.NAME_CHANGE)
                .filter(review -> review.getStatus() != ReviewStatus.APPROVED).map(NameRequest::from).orElse(null);
        return HostProfileView.of(host, imageViews.find(host.getProfileImageId()),
                host.getSpaceImageIds().stream().map(imageViews::find).toList(), nameRequest);
    }
}
