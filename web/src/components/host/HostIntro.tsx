import { UserRound } from 'lucide-react';

import { Photo } from '@/components/display/Photo';

type HostIntroProps = { activityName: string; profileImageUrl: string | null; intro: string };

/** 손님에게 보이는 호스트 소개. 프로그램 상세(C-03)와 호스트 프로필(H-09)의 미리보기가 함께 쓴다 */
export function HostIntro({ activityName, profileImageUrl, intro }: HostIntroProps) {
  return (
    <div className="flex min-w-0 flex-col gap-3">
      <div className="flex items-center gap-3">
        <Photo
          src={profileImageUrl}
          alt={`${activityName} 프로필 사진`}
          icon={UserRound}
          className="size-12 shrink-0 rounded-pill"
        />
        <p className="min-w-0 font-bold break-words">{activityName}</p>
      </div>
      <p className="break-words whitespace-pre-line">{intro}</p>
    </div>
  );
}
