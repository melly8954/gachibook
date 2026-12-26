import { Button } from '@/components/ui/Button';
import { editButtonId } from '@/lib/list/useInlineEdit';

type RowActionsProps = {
  id: number;
  disabled: boolean;
  /** 이 행을 삭제할 수 없는 까닭을 적은 글의 id. 있으면 삭제를 막는다 */
  deleteBlockedBy?: string;
  onEdit: () => void;
  onDelete: () => void;
};

/** 목록 안 편집 행의 수정과 삭제 버튼 */
export function RowActions({ id, disabled, deleteBlockedBy, onEdit, onDelete }: RowActionsProps) {
  return (
    <span className="flex gap-1.5">
      <Button id={editButtonId(id)} disabled={disabled} onClick={onEdit}>
        수정
      </Button>
      <Button disabled={disabled || Boolean(deleteBlockedBy)} aria-describedby={deleteBlockedBy} onClick={onDelete}>
        삭제
      </Button>
    </span>
  );
}
