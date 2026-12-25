import { ArrowRight, IdCard, Landmark, PenTool } from 'lucide-react';
import { EXAM_LIST } from '@/src/data/exams';
import type { ExamId } from '@/src/types/exam';

interface ExamHomeProps {
  onSelectExam: (examId: ExamId) => void;
}

const EXAM_ICONS: Record<ExamId, typeof Landmark> = {
  ibps: Landmark,
  upsc: IdCard,
  ssc: PenTool,
};

export function ExamHome({ onSelectExam }: ExamHomeProps) {
  return (
    <main className="flex-1 w-full max-w-md md:max-w-4xl mx-auto px-page-margin md:px-6 py-gutter-xl md:py-16 pb-24 md:pb-16 flex flex-col justify-center gap-gutter-xl md:gap-10">
      <section className="flex flex-col gap-gutter-xs md:gap-2 text-center max-w-xl mx-auto">
        <h1 className="font-headline text-headline-lg-mobile md:text-display-lg text-light-on-surface text-balance">
          Select your exam
        </h1>
        <p className="font-body text-body-md md:text-body-lg text-light-on-surface-variant text-pretty">
          Choose an exam portal to upload and resize your photo &amp; signature.
        </p>
      </section>

      <section
        className="grid grid-cols-1 md:grid-cols-3 gap-gutter-lg md:gap-5"
        aria-label="Exam selection"
      >
        {EXAM_LIST.map((exam) => {
          const Icon = EXAM_ICONS[exam.id];
          return (
            <button
              key={exam.id}
              type="button"
              onClick={() => onSelectExam(exam.id)}
              className="group w-full min-h-[76px] md:min-h-[168px] px-gutter-xl py-gutter-lg md:p-6 rounded-lg bg-accent-orange text-on-accent-orange shadow-[0_6px_18px_rgba(194,65,12,0.24)] hover:bg-accent-orange-hover active:scale-[0.99] transition-all duration-state-change ease-state-change flex items-center md:flex-col md:items-start justify-between gap-gutter-md focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-accent-orange focus-visible:ring-offset-2"
            >
              <div className="flex items-center md:w-full md:justify-between gap-gutter-md min-w-0">
                <span className="w-11 h-11 md:w-12 md:h-12 shrink-0 rounded-md bg-on-accent-orange/15 text-on-accent-orange flex items-center justify-center">
                  <Icon className="w-6 h-6" strokeWidth={2} aria-hidden="true" />
                </span>
                <ArrowRight
                  className="hidden md:block w-5 h-5 shrink-0 transition-transform duration-state-change group-hover:translate-x-1"
                  strokeWidth={2.2}
                  aria-hidden="true"
                />
                <div className="flex md:hidden flex-col items-start text-left min-w-0">
                  <span className="font-headline text-headline-md leading-tight">{exam.name}</span>
                  <span className="font-mono text-mono-sm tabular-nums">{exam.summaryRange}</span>
                </div>
              </div>

              <div className="hidden md:flex flex-col items-start text-left min-w-0 gap-0.5">
                <span className="font-headline text-[28px] leading-tight">{exam.name}</span>
                <span className="font-mono text-mono-sm tabular-nums text-on-accent-orange/95">
                  {exam.summaryRange}
                </span>
              </div>

              <ArrowRight
                className="md:hidden w-[22px] h-[22px] shrink-0 transition-transform duration-state-change group-hover:translate-x-0.5"
                strokeWidth={2.2}
                aria-hidden="true"
              />
            </button>
          );
        })}
      </section>

      <p className="font-label text-label-sm text-light-on-surface-variant text-center text-pretty px-gutter-sm">
        Check limits in your exam notification. Not a government app.
      </p>
    </main>
  );
}
