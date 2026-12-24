'use client';

import { useFormState } from 'react-hook-form';

import { Button } from '@/components/ui/Button';

/** AppForm 안의 저장 버튼. 저장하는 동안 다시 누를 수 없다 */
export function SubmitButton({ children }: { children: React.ReactNode }) {
  const { isSubmitting } = useFormState();
  return (
    <Button type="submit" variant="primary" loading={isSubmitting}>
      {children}
    </Button>
  );
}
