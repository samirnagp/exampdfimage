import { useEffect, useState } from 'react';
import {
  CloudUpload,
  Download,
  Eye,
  FileText,
  FolderOpen,
  Trash2,
  X,
} from 'lucide-react';
import { dataUrlToBlob, ensureJpegBytes, triggerBlobDownload } from '@/src/lib/imageProcessor';
import { buildExamPdfBlob } from '@/src/lib/pdfBuilder';
import type { ExamId, SavedDownload } from '@/src/types/exam';

interface DownloadPageProps {
  downloads: SavedDownload[];
  isLoading: boolean;
  onDelete: (id: string) => Promise<void>;
  onClearAll: () => Promise<void>;
  onGoToUpload: () => void;
}

type FilterOption = 'all' | ExamId;

function formatRelativeTime(timestamp: number): string {
  const diffSec = Math.max(0, Math.floor((Date.now() - timestamp) / 1000));
  if (diffSec < 60) return 'Just now';
  const diffMin = Math.floor(diffSec / 60);
  if (diffMin < 60) return `${diffMin}m ago`;
  const diffHr = Math.floor(diffMin / 60);
  if (diffHr < 24) return `${diffHr}h ago`;
  return new Date(timestamp).toLocaleDateString('en-IN', {
    day: 'numeric',
    month: 'short',
  });
}

export function DownloadPage({
  downloads,
  isLoading,
  onDelete,
  onClearAll,
  onGoToUpload,
}: DownloadPageProps) {
  const [filter, setFilter] = useState<FilterOption>('all');
  const [previewItem, setPreviewItem] = useState<SavedDownload | null>(null);
  const [confirmClear, setConfirmClear] = useState(false);

  useEffect(() => {
    if (!previewItem) return;
    const onKeyDown = (e: KeyboardEvent) => {
      if (e.key === 'Escape') setPreviewItem(null);
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [previewItem]);

  const filtered = filter === 'all' ? downloads : downloads.filter((d) => d.examId === filter);

  const handleDownloadImage = (item: SavedDownload) => {
    const blob = dataUrlToBlob(item.dataUrl, item.format);
    triggerBlobDownload(blob, item.filename);
  };

  const handleDownloadPdf = async (item: SavedDownload) => {
    const jpegBytes = await ensureJpegBytes(item.dataUrl, item.width, item.height);
    const kindLabel = item.kind === 'photo' ? 'Photograph' : 'Signature';
    const pdfBlob = buildExamPdfBlob(
      `${item.examName} — ${kindLabel}`,
      `Prepared on-device · ${item.width} × ${item.height} px · ${item.sizeKB.toFixed(1)} KB`,
      [
        {
          label: `${item.examName} ${kindLabel}`,
          sublabel: `${item.width} × ${item.height} px  |  ${item.sizeKB.toFixed(1)} KB`,
          jpegBytes,
          pixelWidth: item.width,
          pixelHeight: item.height,
        },
      ]
    );
    const pdfName = item.filename.replace(/\.(jpg|jpeg|png)$/i, '.pdf');
    triggerBlobDownload(pdfBlob, pdfName);
  };

  return (
    <main className="flex-1 w-full max-w-md md:max-w-4xl mx-auto px-page-margin md:px-6 py-gutter-lg md:py-8 pb-28 md:pb-16 flex flex-col gap-gutter-lg md:gap-6">
      {/* Header Row */}
      <div className="flex flex-col sm:flex-row sm:items-end justify-between gap-gutter-md">
        <div className="space-y-1">
          <h1 className="font-headline text-headline-lg-mobile md:text-headline-lg text-light-on-surface leading-tight">
            Downloads
          </h1>
          <p className="font-body text-body-md text-light-on-surface-variant">
            Saved on this device only. Re-download anytime as JPG, PNG, or PDF.
          </p>
        </div>

        {downloads.length > 0 && (
          <div className="shrink-0">
            {!confirmClear ? (
              <button
                type="button"
                onClick={() => setConfirmClear(true)}
                className="min-h-[40px] px-3 rounded-md text-label-md text-light-error hover:bg-light-error-container/50 inline-flex items-center gap-1.5 transition-colors"
              >
                <Trash2 className="w-4 h-4" aria-hidden="true" />
                <span>Clear all</span>
              </button>
            ) : (
              <div className="inline-flex items-center gap-1.5">
                <button
                  type="button"
                  onClick={() => {
                    void onClearAll();
                    setConfirmClear(false);
                  }}
                  className="min-h-[38px] px-3 rounded-md bg-light-error text-light-on-error text-label-md transition-opacity hover:opacity-90"
                >
                  Confirm clear
                </button>
                <button
                  type="button"
                  onClick={() => setConfirmClear(false)}
                  className="min-h-[38px] px-3 rounded-md border border-light-outline-variant bg-light-surface-container-lowest text-light-on-surface text-label-md"
                >
                  Cancel
                </button>
              </div>
            )}
          </div>
        )}
      </div>

      {/* Filter Bar */}
      {downloads.length > 0 && (
        <div
          className="inline-flex items-center gap-1 p-1 bg-light-surface-container rounded-lg self-start"
          role="group"
          aria-label="Filter downloads by exam"
        >
          {(
            [
              { id: 'all', label: 'All' },
              { id: 'ibps', label: 'IBPS' },
              { id: 'upsc', label: 'UPSC' },
              { id: 'ssc', label: 'SSC' },
            ] as Array<{ id: FilterOption; label: string }>
          ).map((opt) => {
            const active = filter === opt.id;
            return (
              <button
                key={opt.id}
                type="button"
                onClick={() => setFilter(opt.id)}
                aria-pressed={active}
                className={`min-h-[38px] px-3.5 rounded-md font-label text-label-md whitespace-nowrap transition-colors ${
                  active
                    ? 'bg-light-surface-container-lowest text-light-on-surface shadow-sm'
                    : 'text-light-on-surface-variant hover:text-light-on-surface'
                }`}
              >
                {opt.label}
              </button>
            );
          })}
        </div>
      )}

      {/* List / Loading / Empty States */}
      {isLoading ? (
        <div className="py-16 text-center text-body-md text-light-on-surface-variant">
          Loading saved files…
        </div>
      ) : downloads.length === 0 ? (
        <section className="rounded-lg bg-light-surface-container-lowest border border-light-outline-variant px-6 py-12 flex flex-col items-center text-center gap-4">
          <span className="w-14 h-14 rounded-full bg-light-surface-container-low text-light-primary flex items-center justify-center">
            <FolderOpen className="w-7 h-7" strokeWidth={1.9} aria-hidden="true" />
          </span>
          <div className="space-y-1 max-w-sm">
            <h2 className="font-headline text-headline-md text-light-on-surface">
              No saved files yet
            </h2>
            <p className="text-body-md text-light-on-surface-variant">
              Resize a photo or signature for IBPS, UPSC, or SSC and it will appear right here for quick re-download.
            </p>
          </div>
          <button
            type="button"
            onClick={onGoToUpload}
            className="min-h-[48px] px-6 rounded-md bg-accent-orange hover:bg-accent-orange-hover text-on-accent-orange font-label text-label-lg inline-flex items-center gap-2 transition-colors shadow-[0_6px_18px_rgba(194,65,12,0.20)]"
          >
            <CloudUpload className="w-5 h-5" aria-hidden="true" />
            <span>Upload photo &amp; sign</span>
          </button>
        </section>
      ) : filtered.length === 0 ? (
        <section className="rounded-lg bg-light-surface-container-lowest border border-light-outline-variant px-6 py-10 text-center space-y-2">
          <p className="font-title text-title-md text-light-on-surface">
            No {filter.toUpperCase()} files saved yet
          </p>
          <button
            type="button"
            onClick={() => setFilter('all')}
            className="min-h-[40px] px-4 rounded-md text-label-md text-light-primary hover:bg-light-surface-container-low transition-colors"
          >
            Show all exams
          </button>
        </section>
      ) : (
        <ul className="divide-y divide-light-outline-variant bg-light-surface-container-lowest rounded-lg border border-light-outline-variant overflow-hidden">
          {filtered.map((item) => {
            const ext = item.format === 'image/png' ? 'PNG' : 'JPG';
            const kindLabel = item.kind === 'photo' ? 'Photo' : 'Signature';
            return (
              <li
                key={item.id}
                className="p-gutter-lg flex flex-col sm:flex-row sm:items-center justify-between gap-gutter-md"
              >
                <div className="flex items-center gap-gutter-md min-w-0">
                  <button
                    type="button"
                    onClick={() => setPreviewItem(item)}
                    className="w-16 h-16 shrink-0 rounded-md bg-light-surface-container-low border border-light-outline-variant/70 overflow-hidden flex items-center justify-center focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-accent-orange"
                    aria-label={`Preview ${item.filename}`}
                  >
                    <img
                      src={item.dataUrl}
                      alt={item.filename}
                      className="w-full h-full object-contain bg-white"
                    />
                  </button>

                  <div className="min-w-0 flex flex-col gap-0.5">
                    <p className="font-title text-title-md text-light-on-surface truncate">
                      {item.filename}
                    </p>
                    <p className="font-mono text-mono-sm tabular-nums text-light-on-surface-variant flex flex-wrap items-center gap-x-1.5">
                      <span>{item.examName}</span>
                      <span aria-hidden="true">·</span>
                      <span>{kindLabel}</span>
                      <span aria-hidden="true">·</span>
                      <span>{item.width}×{item.height} px</span>
                      <span aria-hidden="true">·</span>
                      <span>{item.sizeKB.toFixed(1)} KB</span>
                      <span aria-hidden="true">·</span>
                      <span>{ext}</span>
                    </p>
                    <p className="text-label-sm text-light-outline">
                      {formatRelativeTime(item.createdAt)}
                    </p>
                  </div>
                </div>

                <div className="flex items-center gap-1.5 sm:shrink-0">
                  <button
                    type="button"
                    onClick={() => handleDownloadImage(item)}
                    className="flex-1 sm:flex-none min-h-[42px] px-3.5 rounded-md bg-accent-orange hover:bg-accent-orange-hover text-on-accent-orange font-label text-label-md inline-flex items-center justify-center gap-1.5 whitespace-nowrap transition-colors"
                  >
                    <Download className="w-4 h-4 shrink-0" aria-hidden="true" />
                    <span>{ext}</span>
                  </button>
                  <button
                    type="button"
                    onClick={() => void handleDownloadPdf(item)}
                    className="min-h-[42px] px-3 rounded-md bg-light-surface-container-low hover:bg-light-surface-container border border-light-outline-variant text-light-primary font-label text-label-md inline-flex items-center justify-center gap-1 whitespace-nowrap transition-colors"
                    aria-label={`Download ${item.filename} as PDF`}
                  >
                    <FileText className="w-4 h-4 shrink-0" aria-hidden="true" />
                    <span>PDF</span>
                  </button>
                  <button
                    type="button"
                    onClick={() => setPreviewItem(item)}
                    aria-label={`Inspect ${item.filename}`}
                    className="min-h-[42px] min-w-[42px] rounded-md border border-light-outline-variant bg-light-surface-container-lowest hover:bg-light-surface-container-low text-light-on-surface inline-flex items-center justify-center transition-colors"
                  >
                    <Eye className="w-4 h-4" aria-hidden="true" />
                  </button>
                  <button
                    type="button"
                    onClick={() => void onDelete(item.id)}
                    aria-label={`Delete ${item.filename}`}
                    className="min-h-[42px] min-w-[42px] rounded-md border border-light-outline-variant bg-light-surface-container-lowest hover:bg-light-error-container/50 text-light-error inline-flex items-center justify-center transition-colors"
                  >
                    <Trash2 className="w-4 h-4" aria-hidden="true" />
                  </button>
                </div>
              </li>
            );
          })}
        </ul>
      )}

      {/* Full Preview Modal */}
      {previewItem && (
        <div
          role="dialog"
          aria-modal="true"
          aria-label={`Preview ${previewItem.filename}`}
          onClick={() => setPreviewItem(null)}
          className="fixed inset-0 z-50 bg-light-on-background/60 backdrop-blur-sm p-4 flex items-center justify-center"
        >
          <div
            onClick={(e) => e.stopPropagation()}
            className="w-full max-w-md rounded-xl bg-light-surface-container-lowest border border-light-outline-variant shadow-xl overflow-hidden flex flex-col"
          >
            <div className="px-4 py-3 border-b border-light-outline-variant flex items-center justify-between gap-2">
              <div className="min-w-0">
                <p className="font-title text-title-md text-light-on-surface truncate">
                  {previewItem.filename}
                </p>
                <p className="font-mono text-mono-sm tabular-nums text-light-on-surface-variant">
                  {previewItem.width} × {previewItem.height} px · {previewItem.sizeKB.toFixed(1)} KB
                </p>
              </div>
              <button
                type="button"
                onClick={() => setPreviewItem(null)}
                aria-label="Close preview"
                className="min-h-[40px] min-w-[40px] rounded-md hover:bg-light-surface-container-low text-light-on-surface inline-flex items-center justify-center"
              >
                <X className="w-5 h-5" aria-hidden="true" />
              </button>
            </div>

            <div className="p-6 bg-light-surface-container-low flex items-center justify-center min-h-[240px]">
              <img
                src={previewItem.dataUrl}
                alt={previewItem.filename}
                className="max-w-full max-h-[320px] bg-white shadow-md object-contain"
              />
            </div>

            <div className="p-4 flex items-center gap-2 border-t border-light-outline-variant">
              <button
                type="button"
                onClick={() => handleDownloadImage(previewItem)}
                className="flex-1 min-h-[44px] px-4 rounded-md bg-accent-orange hover:bg-accent-orange-hover text-on-accent-orange font-label text-label-md inline-flex items-center justify-center gap-2 transition-colors"
              >
                <Download className="w-4 h-4" aria-hidden="true" />
                <span>Download {previewItem.format === 'image/png' ? 'PNG' : 'JPG'}</span>
              </button>
              <button
                type="button"
                onClick={() => void handleDownloadPdf(previewItem)}
                className="min-h-[44px] px-4 rounded-md bg-light-surface-container-low hover:bg-light-surface-container border border-light-outline-variant text-light-primary font-label text-label-md inline-flex items-center justify-center gap-1.5 transition-colors"
              >
                <FileText className="w-4 h-4" aria-hidden="true" />
                <span>PDF</span>
              </button>
            </div>
          </div>
        </div>
      )}
    </main>
  );
}
