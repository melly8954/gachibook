'use client';

import { CircleAlert } from 'lucide-react';
import { useId } from 'react';
import { useFormContext } from 'react-hook-form';

import { CATEGORY_ICONS, CategoryIcon } from './CategoryIcon';

/** AppForm 안에서 카테고리 아이콘 하나를 고르는 칸 */
export function CategoryIconField({ name, label }: { name: string; label: string }) {
  const id = useId();
  const { register, getFieldState, formState } = useFormContext();
  const error = getFieldState(name, formState).error?.message;
  return (
    <fieldset aria-describedby={error && `${id}-error`} className="flex flex-col gap-1.5">
      <legend className="mb-1.5 font-bold">
        {label}
        <span aria-hidden className="ml-1 text-primary">
          *
        </span>
      </legend>
      <div className="flex max-w-[520px] flex-wrap gap-1.5">
        {CATEGORY_ICONS.map((icon) => (
          <label
            key={icon.name}
            title={icon.label}
            className="relative flex size-9 cursor-pointer items-center justify-center rounded-admin-control border border-divider bg-background has-checked:border-primary has-checked:bg-selected has-checked:text-selected-text has-focus-visible:outline-2 has-focus-visible:outline-offset-2 has-focus-visible:outline-primary"
          >
            <input type="radio" value={icon.name} aria-label={icon.label} className="sr-only" {...register(name)} />
            <CategoryIcon name={icon.name} />
          </label>
        ))}
      </div>
      {error && (
        <p id={`${id}-error`} className="flex items-center gap-1 text-admin-caption text-error">
          <CircleAlert aria-hidden className="size-4 shrink-0" />
          {error}
        </p>
      )}
    </fieldset>
  );
}
