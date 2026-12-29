import { SubmitButton } from '@/components/form/SubmitButton';
import { Button } from '@/components/ui/Button';

type FormButtonsProps = {
  /** 있으면 창 안의 양식이다 */
  onClose?: () => void;
  children: React.ReactNode;
};

/** 회원 정보 양식의 버튼. 펼친 양식에는 저장만, 창에는 닫기를 함께 둔다 (004 C-11, C-18) */
export function FormButtons({ onClose, children }: FormButtonsProps) {
  if (!onClose) {
    return <SubmitButton>{children}</SubmitButton>;
  }
  return (
    <div className="flex justify-end gap-2">
      <Button onClick={onClose}>닫기</Button>
      <SubmitButton>{children}</SubmitButton>
    </div>
  );
}
