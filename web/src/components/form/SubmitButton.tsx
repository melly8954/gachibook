'use client';

import { useFormState } from 'react-hook-form';

import { Button } from '@/components/ui/Button';

import { useFormId } from './AppForm';

type SubmitButtonProps = {
  /** 화면에 더 중요한 저장이 따로 있으면 secondary (ui-design 8장) */
  variant?: 'primary' | 'secondary';
  disabled?: boolean;
  children: React.ReactNode;
};

/** AppForm 안의 저장 버튼. 저장하는 동안 다시 누를 수 없다 */
export function SubmitButton({ variant = 'primary', disabled, children }: SubmitButtonProps) {
  const { isSubmitting } = useFormState();
  return (
    <Button type="submit" form={useFormId()} variant={variant} disabled={disabled} loading={isSubmitting}>
      {children}
    </Button>
  );
}
