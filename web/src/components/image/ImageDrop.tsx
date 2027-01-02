'use client';

import { IMAGE_RULES } from '@gachibook/shared';
import { LoaderCircle, Upload } from 'lucide-react';
import { useId, useState } from 'react';

import { RejectedImages } from './RejectedImages';
import { useImageUpload, type ImagePurpose, type UploadedImage } from './useImageUpload';

type ImageDropProps = {
  /** 화면 낭독기가 읽는 이름. 예: 공간 사진 추가 */
  label: string;
  purpose: ImagePurpose;
  max: number;
  /** 지금 더 올릴 수 있는 장수. 0이면 막는다 */
  room: number;
  disabled?: boolean;
  /** 양식에서 쓸 때의 칸 이름. 이 칸에 오류가 있으면 초점이 온다 */
  name?: string;
  /** 칸 아래에 보인 오류의 id */
  errorId?: string;
  onUploaded: (image: UploadedImage) => void | Promise<unknown>;
};

/** 파일을 끌어다 놓거나 눌러서 고르는 올리기 칸 (ui-design 8장 "구역을 나눈 화면") */
export function ImageDrop({ label, purpose, max, room, disabled = false, name, errorId, onUploaded }: ImageDropProps) {
  const { uploading, rejected, pick } = useImageUpload({ purpose, max, room, onUploaded });
  const [over, setOver] = useState(false);
  const rejectedId = useId();
  const isFull = room === 0;
  const blocked = disabled || isFull || uploading;
  const drag = (event: React.DragEvent, isOver: boolean) => {
    // 막은 칸에 놓아도 브라우저가 그 파일을 열지 않게 함
    event.preventDefault();
    setOver(isOver && !blocked);
  };
  return (
    <div>
      <label
        onDragOver={(event) => drag(event, true)}
        onDragLeave={(event) => drag(event, false)}
        onDrop={(event) => {
          drag(event, false);
          const files = [...event.dataTransfer.files];
          if (!blocked && files.length > 0) {
            pick(files);
          }
        }}
        className={`flex min-h-28 flex-col items-center justify-center gap-1 rounded-admin-control border border-dashed px-4 py-3 text-center has-focus-visible:outline-2 has-focus-visible:outline-offset-2 has-focus-visible:outline-primary ${over ? 'border-primary-fill bg-selected text-selected-text' : 'border-input-border'} ${blocked ? 'text-text-disabled' : 'cursor-pointer'}`}
      >
        {uploading ? (
          <LoaderCircle aria-hidden className="size-5 animate-spin" />
        ) : (
          <Upload aria-hidden className="size-5" />
        )}
        <span aria-hidden className="font-bold">
          {isFull ? `${max}장을 모두 올렸어요` : '사진을 여기로 끌어다 놓으세요'}
        </span>
        <span aria-hidden className="text-admin-caption">
          {isFull ? '사진을 빼면 다시 올릴 수 있어요.' : '또는 눌러서 파일 고르기'}
        </span>
        <input
          type="file"
          aria-label={label}
          name={name}
          aria-invalid={errorId ? true : undefined}
          aria-describedby={errorId ? `${errorId} ${rejectedId}` : rejectedId}
          accept={IMAGE_RULES.types.join(',')}
          multiple={max > 1}
          disabled={blocked}
          className="sr-only"
          onChange={(event) => {
            const files = [...(event.target.files ?? [])];
            // 같은 파일을 다시 골라도 change가 일어나게 함
            event.target.value = '';
            pick(files);
          }}
        />
      </label>
      <RejectedImages id={rejectedId} messages={rejected} />
    </div>
  );
}

/** 올릴 수 있는 파일의 조건과 사진을 고를 때 지킬 것 */
export function ImageGuide({ items }: { items: string[] }) {
  return (
    <ul className="list-disc pl-5 text-admin-caption text-text-muted">
      <li>JPG, PNG, WEBP 파일. 한 장에 10MB, 가로와 세로 8,000픽셀까지 올릴 수 있어요.</li>
      {items.map((item) => (
        <li key={item}>{item}</li>
      ))}
    </ul>
  );
}
