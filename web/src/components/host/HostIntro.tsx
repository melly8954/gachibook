import { UserRound } from 'lucide-react';

import { Photo } from '@/components/display/Photo';

/** 공간 사진의 비율. 수에 맞춰 한 줄을 채운다 (ui-design 8장 "호스트 영역") */
const RATIOS = ['aspect-[5/2]', 'aspect-[3/2]', 'aspect-[4/3]'];

type HostIntroProps = {
  activityName: string;
  profileImageUrl: string | null;
  intro: string;
  spaceImageUrls: string[];
  /** 활동명 아래의 한 줄 */
  summary?: string;
  /** 오른쪽 위의 버튼 */
  action?: React.ReactNode;
};

/** 손님에게 보이는 호스트 소개. 프로그램 상세(C-03)와 호스트 프로필(H-09)의 미리보기가 함께 쓴다 */
export function HostIntro({ activityName, profileImageUrl, intro, spaceImageUrls, summary, action }: HostIntroProps) {
  return (
    <div className="flex min-w-0 flex-col gap-4 rounded-card bg-surface p-4 md:p-6">
      <div className="flex flex-wrap items-center gap-x-4 gap-y-3">
        <Photo
          src={profileImageUrl}
          alt={`${activityName} 프로필 사진`}
          icon={UserRound}
          className="size-18 shrink-0 rounded-pill"
        />
        <div className="min-w-32 flex-1">
          <p className="text-subtitle break-words">{activityName}</p>
          {summary && <p className="text-caption text-text-muted">{summary}</p>}
        </div>
        {action}
      </div>
      <p className="break-words whitespace-pre-line">{intro}</p>
      {spaceImageUrls.length > 0 && (
        <ul className="flex gap-2">
          {spaceImageUrls.map((url, index) => (
            <li key={url} className="min-w-0 flex-1">
              <Photo
                src={url}
                alt={`${activityName} 공간 사진 ${index + 1}`}
                className={`w-full rounded-control ${RATIOS[spaceImageUrls.length - 1]}`}
                lazy
              />
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}
