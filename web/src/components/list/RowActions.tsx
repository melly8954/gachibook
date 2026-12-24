import { Button } from '@/components/ui/Button';
import { editButtonId } from '@/lib/list/useInlineEdit';

type RowActionsProps = { id: number; disabled: boolean; onEdit: () => void; onDelete: () => void };

/** 목록 안 편집 행의 수정과 삭제 버튼 */
export function RowActions({ id, disabled, onEdit, onDelete }: RowActionsProps) {
  return (
    <span className="flex gap-1.5">
      <Button id={editButtonId(id)} disabled={disabled} onClick={onEdit}>
        수정
      </Button>
      <Button disabled={disabled} onClick={onDelete}>
        삭제
      </Button>
    </span>
  );
}
