import type { components } from '@gachibook/api-types';
import { useRef, useState } from 'react';

import { apiFetch } from '@/lib/api/client';
import { PROFILE_API, readProfile, type HostProfile } from '@/lib/host/profile';

type ProfileFormBody = components['schemas']['HostProfileForm'];
type Change = Partial<Omit<ProfileFormBody, 'version'>>;

export const imageIds = (images: { imageId: number }[]) => images.map(({ imageId }) => imageId);

const toBody = ({ kind, intro, phone, businessName, businessNumber, profileImage, spaceImages, version }: HostProfile) => ({
  kind,
  intro,
  phone,
  businessName,
  businessNumber,
  profileImageId: profileImage?.imageId ?? null,
  spaceImageIds: imageIds(spaceImages),
  version,
});

/**
 * 설정(H-09)의 구역마다 따로 하는 저장
 *
 * 서버는 프로필 전체와 version을 받으므로 나머지는 이 화면이 마지막으로 받은 값으로 채운다.
 *
 * @param onSaved 새 프로필을 받을 때마다 부른다
 */
export function useProfileSave(initial: HostProfile, onSaved: (profile: HostProfile) => void) {
  const [profile, setProfile] = useState(initial);
  const latest = useRef(initial);
  // 앞선 저장이 돌려준 version을 다음 저장이 쓰게 한 번에 하나씩 보냄
  const queue = useRef<Promise<unknown>>(Promise.resolve());

  const adopt = (next: HostProfile) => {
    latest.current = next;
    setProfile(next);
    onSaved(next);
    return next;
  };
  /** @param base 고치기 시작한 프로필과 그 구역의 값을 읽는 함수. 다른 곳에서 그 값을 바꿨으면 옛 version을 보내 서버가 거절하게 한다 (001 FR-022) */
  const save = (change: Change, base?: { profile: HostProfile; read: (profile: HostProfile) => unknown }) => {
    const saving = queue.current.then(async () => {
      const body = { ...toBody(latest.current), ...change };
      if (base && JSON.stringify(base.read(base.profile)) !== JSON.stringify(base.read(latest.current))) {
        body.version = base.profile.version;
      }
      return adopt(await apiFetch<HostProfile>(PROFILE_API, { method: 'PUT', json: body }));
    });
    queue.current = saving.catch(() => undefined);
    return saving;
  };
  return {
    profile,
    save,
    adopt,
    reload: async () => adopt(await readProfile()),
    /** 마지막으로 받은 프로필. 저장을 기다린 뒤에 읽을 때 쓴다 */
    current: () => latest.current,
  };
}

export type ProfileSaver = ReturnType<typeof useProfileSave>;
