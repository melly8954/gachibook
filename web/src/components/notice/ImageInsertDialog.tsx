'use client';

import { imageMarkdown } from '@gachibook/shared';
import { useId, useState } from 'react';

import { Dialog } from '@/components/feedback/Dialog';
import { controlClass } from '@/components/form/fieldStyle';
import { ImagePicker } from '@/components/image/ImagePicker';
import type { UploadedImage } from '@/components/image/useImageUpload';
import { Button } from '@/components/ui/Button';

type ImageInsertDialogProps = {
  open: boolean;
  /** 올린 사진과 본문에 넣을 표기 */
  onInsert: (image: UploadedImage, markdown: string) => void;
  onClose: () => void;
};

/** 본문에 넣을 이미지를 올리고 설명을 받는 창 (010 A-19, research R6) */
export function ImageInsertDialog({ open, onInsert, onClose }: ImageInsertDialogProps) {
  return (
    <Dialog open={open} title="이미지 넣기" onEscape={onClose}>
      {/* 열 때마다 빈 칸에서 시작하게 닫으면 지움 */}
      {open && <Content onInsert={onInsert} onClose={onClose} />}
    </Dialog>
  );
}

function Content({ onInsert, onClose }: Omit<ImageInsertDialogProps, 'open'>) {
  const id = useId();
  const [images, setImages] = useState<UploadedImage[]>([]);
  const [alt, setAlt] = useState('');
  const [image] = images;
  const insert = () => image && onInsert(image, imageMarkdown(image.imageId, alt.trim()));
  return (
    <>
      <div className="mt-4 flex flex-col gap-4">
        <ImagePicker label="이미지" purpose="NOTICE" max={1} value={images} onChange={setImages} />
        <div className="flex flex-col gap-1.5">
          <label htmlFor={id} className="font-bold">
            이미지 설명
          </label>
          <input
            id={id}
            value={alt}
            onChange={(event) => setAlt(event.target.value)}
            onKeyDown={(event) => {
              // 창이 공지 양식 안에 있어 그대로 두면 공지가 저장됨
              if (event.key === 'Enter' && !event.nativeEvent.isComposing) {
                event.preventDefault();
                insert();
              }
            }}
            aria-describedby={`${id}-hint`}
            className={controlClass(true)}
          />
          <p id={`${id}-hint`} className="text-admin-caption text-text-muted">
            화면을 볼 수 없는 사용자에게 읽어 주는 글입니다. 꾸미기만 하는 이미지면 비워 둡니다.
          </p>
        </div>
      </div>
      <div className="mt-5 flex justify-end gap-2">
        <Button onClick={onClose}>닫기</Button>
        <Button variant="primary" disabled={!image} onClick={insert}>
          넣기
        </Button>
      </div>
    </>
  );
}
