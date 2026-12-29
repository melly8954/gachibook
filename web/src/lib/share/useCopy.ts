import { useToast } from '@/components/feedback/Toast';

/** 글을 클립보드에 복사하고 결과를 알린다. 복사했는지를 돌려준다 */
export function useCopy() {
  const toast = useToast();
  return async (text: string, done: string, failed: string): Promise<boolean> => {
    try {
      await navigator.clipboard.writeText(text);
      toast.success(done);
      return true;
    } catch {
      // PC의 IP로 연 개발 화면처럼 https가 아니면 클립보드를 쓸 수 없음
      toast.error(failed);
      return false;
    }
  };
}
