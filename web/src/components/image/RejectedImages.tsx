'use client';

import { useArea } from '@/lib/area/AreaProvider';

/** 올리지 못한 파일과 그 이유 (001 FR-021) */
export function RejectedImages({ id, messages }: { id: string; messages: string[] }) {
  const { copy } = useArea();
  return (
    messages.length > 0 && (
      <div id={id} role="alert" className="mt-2 text-admin-caption text-error">
        <p className="font-bold">{copy.imageRejected}</p>
        <ul>
          {messages.map((message, index) => (
            <li key={index}>{message}</li>
          ))}
        </ul>
      </div>
    )
  );
}
