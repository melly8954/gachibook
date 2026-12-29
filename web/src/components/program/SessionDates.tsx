import { groupSessionsByMonth } from '@gachibook/shared';

type SessionDatesProps = {
  /** 시간 순서 */
  startAts: string[];
  /** 지난 회차의 수 */
  pastCount?: number;
  /** 다음 회차의 순서(0부터) */
  nextOrder?: number | null;
};

/** 과정형의 모든 회차 날짜를 월별로 보인다 (007 contracts/screens.md 5장, ui-design 8장) */
export function SessionDates({ startAts, pastCount = 0, nextOrder = null }: SessionDatesProps) {
  const { time, months } = groupSessionsByMonth(startAts);
  return (
    <div className="flex flex-col gap-3">
      {time && <p>{`${startAts.length}회 모두 ${time}에 시작해요.`}</p>}
      <dl className="grid grid-cols-[auto_minmax(0,1fr)] gap-3">
        {months.map(({ name, sessions }) => (
          <div key={name} className="contents">
            <dt className="flex h-10 min-w-10 items-center font-bold whitespace-nowrap md:min-w-14">{name}</dt>
            <dd>
              <ul className="flex flex-wrap gap-2">
                {sessions.map(({ order, label }) => {
                  const isNext = order === nextOrder;
                  const isPast = order < pastCount;
                  const look = isNext
                    ? 'border-primary-fill bg-selected text-selected-text'
                    : isPast
                      ? 'border-transparent bg-surface text-text-muted'
                      : 'border-divider';
                  return (
                    <li
                      key={order}
                      className={`flex h-10 items-center rounded-control border px-2.5 tabular-nums ${look}`}
                    >
                      {(isNext || isPast) && <span className="sr-only">{isNext ? '다음 회차 ' : '지난 회차 '}</span>}
                      {label}
                    </li>
                  );
                })}
              </ul>
            </dd>
          </div>
        ))}
      </dl>
    </div>
  );
}
