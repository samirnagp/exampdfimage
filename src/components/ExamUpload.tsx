import { useState } from 'react';
import { ArrowLeft, CheckCircle2, Download, FileText } from 'lucide-react';
import { createDefaultSettings, EXAM_LIST, EXAM_MAP } from '@/src/data/exams';
import { ensureJpegBytes, triggerBlobDownload } from '@/src/lib/imageProcessor';
import { buildExamPdfBlob } from '@/src/lib/pdfBuilder';
import type {
  AssetKind,
  EditSettings,
  ExamId,
  ProcessedAsset,
} from '@/src/types/exam';
import { AssetEditorCard } from './AssetEditorCard';

interface SlotState {
  file: File | null;
  image: HTMLImageElement | null;
  previewUrl: string | null;
  settings: EditSettings;
  processed: ProcessedAsset | null;
}

interface ExamUploadProps {
  selectedExam: ExamId;
  onChangeExam: (examId: ExamId) => void;
  onBackHome: () => void;
  onSaveAsset: (examId: ExamId, kind: AssetKind, asset: ProcessedAsset) => Promise<void>;
}

export function ExamUpload({
  selectedExam,
  onChangeExam,
  onBackHome,
  onSaveAsset,
}: ExamUploadProps) {
  const exam = EXAM_MAP[selectedExam];
  const [mobileTab, setMobileTab] = useState<AssetKind>('photo');
  const [combinedNotice, setCombinedNotice] = useState<string | null>(null);

  const [photoState, setPhotoState] = useState<SlotState>(() => ({
    file: null,
    image: null,
    previewUrl: null,
    settings: createDefaultSettings(selectedExam, 'photo'),
    processed: null,
  }));

  const [signState, setSignState] = useState<SlotState>(() => ({
    file: null,
    image: null,
    previewUrl: null,
    settings: createDefaultSettings(selectedExam, 'signature'),
    processed: null,
  }));

  const handleExamSwitch = (nextExam: ExamId) => {
    if (nextExam === selectedExam) return;
    onChangeExam(nextExam);
    const nextPhotoDefaults = createDefaultSettings(nextExam, 'photo');
    const nextSignDefaults = createDefaultSettings(nextExam, 'signature');

    setPhotoState((prev) => ({
      ...prev,
      settings: {
        ...nextPhotoDefaults,
        rotation: prev.settings.rotation,
        zoom: prev.settings.zoom,
        panX: prev.settings.panX,
        panY: prev.settings.panY,
      },
    }));
    setSignState((prev) => ({
      ...prev,
      settings: {
        ...nextSignDefaults,
        rotation: prev.settings.rotation,
        zoom: prev.settings.zoom,
        panX: prev.settings.panX,
        panY: prev.settings.panY,
      },
    }));
  };

  const bothReady = Boolean(photoState.processed && signState.processed);

  const handleDownloadBoth = async () => {
    if (!photoState.processed || !signState.processed) return;
    triggerBlobDownload(photoState.processed.blob, photoState.processed.filename);
    await onSaveAsset(selectedExam, 'photo', photoState.processed);
    window.setTimeout(() => {
      if (signState.processed) {
        triggerBlobDownload(signState.processed.blob, signState.processed.filename);
      }
    }, 280);
    await onSaveAsset(selectedExam, 'signature', signState.processed);
    setCombinedNotice('Both files downloaded');
    window.setTimeout(() => setCombinedNotice(null), 2600);
  };

  const handleDownloadCombinedPdf = async () => {
    if (!photoState.processed || !signState.processed) return;
    const [photoJpeg, signJpeg] = await Promise.all([
      ensureJpegBytes(
        photoState.processed.dataUrl,
        photoState.processed.width,
        photoState.processed.height
      ),
      ensureJpegBytes(
        signState.processed.dataUrl,
        signState.processed.width,
        signState.processed.height
      ),
    ]);

    const today = new Date().toLocaleDateString('en-IN', {
      day: '2-digit',
      month: 'short',
      year: 'numeric',
    });

    const pdfBlob = buildExamPdfBlob(
      `${exam.name} — Photo & Signature Verification Sheet`,
      `${exam.fullName} · Prepared ${today}`,
      [
        {
          label: 'Photograph',
          sublabel: `${photoState.processed.width} × ${photoState.processed.height} px  |  ${photoState.processed.sizeKB.toFixed(1)} KB`,
          jpegBytes: photoJpeg,
          pixelWidth: photoState.processed.width,
          pixelHeight: photoState.processed.height,
        },
        {
          label: 'Signature',
          sublabel: `${signState.processed.width} × ${signState.processed.height} px  |  ${signState.processed.sizeKB.toFixed(1)} KB`,
          jpegBytes: signJpeg,
          pixelWidth: signState.processed.width,
          pixelHeight: signState.processed.height,
        },
      ]
    );

    triggerBlobDownload(pdfBlob, `${exam.name}_Photo_and_Sign_Sheet.pdf`);
    await onSaveAsset(selectedExam, 'photo', photoState.processed);
    await onSaveAsset(selectedExam, 'signature', signState.processed);
    setCombinedNotice('Combined PDF downloaded');
    window.setTimeout(() => setCombinedNotice(null), 2600);
  };

  return (
    <main className="flex-1 w-full max-w-md md:max-w-5xl mx-auto px-page-margin md:px-6 py-gutter-lg md:py-8 pb-28 md:pb-16 flex flex-col gap-gutter-lg md:gap-6">
      {/* Top Context Row */}
      <div className="flex flex-col md:flex-row md:items-center md:justify-between gap-gutter-md">
        <div className="flex flex-col gap-1">
          <button
            type="button"
            onClick={onBackHome}
            className="self-start min-h-[36px] -ml-1.5 px-1.5 rounded-md inline-flex items-center gap-1.5 text-label-md text-light-primary hover:bg-light-surface-container-low transition-colors"
          >
            <ArrowLeft className="w-4 h-4" aria-hidden="true" />
            <span>All exams</span>
          </button>
          <h1 className="font-headline text-headline-lg-mobile md:text-headline-lg text-light-on-surface leading-tight text-balance">
            {exam.name} photo &amp; signature
          </h1>
          <p className="font-body text-body-md text-light-on-surface-variant text-pretty">
            {exam.disclaimerNote}
          </p>
        </div>

        {/* Exam Switcher Segmented Control */}
        <div
          className="inline-flex items-center gap-1 p-1 bg-light-surface-container rounded-lg self-start md:self-center shrink-0"
          role="group"
          aria-label="Switch exam preset"
        >
          {EXAM_LIST.map((item) => {
            const active = item.id === selectedExam;
            return (
              <button
                key={item.id}
                type="button"
                onClick={() => handleExamSwitch(item.id)}
                aria-pressed={active}
                className={`min-h-[40px] px-4 rounded-md font-label text-label-lg whitespace-nowrap transition-colors duration-state-change focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-accent-orange ${
                  active
                    ? 'bg-accent-orange text-on-accent-orange shadow-sm'
                    : 'text-light-on-surface-variant hover:text-light-on-surface hover:bg-light-surface-container-low'
                }`}
              >
                {item.name}
              </button>
            );
          })}
        </div>
      </div>

      {/* Combined Export Bar when both Photo & Sign are ready */}
      {bothReady && (
        <div className="rounded-lg bg-light-surface-container-low border border-light-outline-variant p-gutter-lg flex flex-col sm:flex-row sm:items-center justify-between gap-gutter-md">
          <div className="flex items-start gap-2.5">
            <CheckCircle2
              className="w-5 h-5 text-light-success shrink-0 mt-0.5"
              aria-hidden="true"
            />
            <div>
              <p className="font-title text-title-md text-light-on-surface">
                {combinedNotice ?? `Both ${exam.name} files are ready`}
              </p>
              <p className="font-mono text-mono-sm tabular-nums text-light-on-surface-variant">
                Photo {photoState.processed?.sizeKB.toFixed(1)} KB · Sign{' '}
                {signState.processed?.sizeKB.toFixed(1)} KB
              </p>
            </div>
          </div>

          <div className="flex flex-wrap items-center gap-2">
            <button
              type="button"
              onClick={() => void handleDownloadBoth()}
              className="min-h-[44px] px-4 rounded-md bg-accent-orange hover:bg-accent-orange-hover text-on-accent-orange font-label text-label-md inline-flex items-center gap-1.5 whitespace-nowrap transition-colors"
            >
              <Download className="w-4 h-4 shrink-0" aria-hidden="true" />
              <span>Download both</span>
            </button>
            <button
              type="button"
              onClick={() => void handleDownloadCombinedPdf()}
              className="min-h-[44px] px-4 rounded-md bg-light-surface-container-lowest hover:bg-light-surface-container border border-light-outline-variant text-light-primary font-label text-label-md inline-flex items-center gap-1.5 whitespace-nowrap transition-colors"
            >
              <FileText className="w-4 h-4 shrink-0" aria-hidden="true" />
              <span>Combined PDF</span>
            </button>
          </div>
        </div>
      )}

      {/* Mobile Tab Switcher: Photo vs Signature */}
      <div
        className="grid lg:hidden grid-cols-2 gap-1 p-1 bg-light-surface-container rounded-lg"
        role="tablist"
        aria-label="Choose image type"
      >
        {(
          [
            { id: 'photo', label: 'Photograph', ready: Boolean(photoState.processed) },
            { id: 'signature', label: 'Signature', ready: Boolean(signState.processed) },
          ] as Array<{ id: AssetKind; label: string; ready: boolean }>
        ).map((tab) => {
          const active = mobileTab === tab.id;
          return (
            <button
              key={tab.id}
              type="button"
              role="tab"
              aria-selected={active}
              onClick={() => setMobileTab(tab.id)}
              className={`min-h-[44px] px-3 rounded-md font-label text-label-lg inline-flex items-center justify-center gap-1.5 whitespace-nowrap transition-colors ${
                active
                  ? 'bg-light-surface-container-lowest text-light-on-surface shadow-sm'
                  : 'text-light-on-surface-variant hover:text-light-on-surface'
              }`}
            >
              <span>{tab.label}</span>
              {tab.ready && (
                <CheckCircle2 className="w-4 h-4 text-light-success shrink-0" aria-hidden="true" />
              )}
            </button>
          );
        })}
      </div>

      {/* Editor Grid: 1 active panel on mobile, side-by-side 2 columns on desktop */}
      <div className="grid grid-cols-1 lg:grid-cols-2 gap-gutter-lg lg:gap-6 items-start">
        <div className={mobileTab === 'photo' ? 'block' : 'hidden lg:block'}>
          <AssetEditorCard
            examId={selectedExam}
            examName={exam.name}
            spec={exam.photo}
            kind="photo"
            settings={photoState.settings}
            onSettingsChange={(settings) => setPhotoState((prev) => ({ ...prev, settings }))}
            onResetSettings={() =>
              setPhotoState((prev) => ({
                ...prev,
                settings: createDefaultSettings(selectedExam, 'photo'),
              }))
            }
            sourceFile={photoState.file}
            sourceImage={photoState.image}
            sourcePreviewUrl={photoState.previewUrl}
            processed={photoState.processed}
            onSourceChange={(file, image, previewUrl) =>
              setPhotoState((prev) => ({ ...prev, file, image, previewUrl }))
            }
            onProcessedChange={(processed) =>
              setPhotoState((prev) => ({ ...prev, processed }))
            }
            onSaveToHistory={(asset) => onSaveAsset(selectedExam, 'photo', asset)}
          />
        </div>

        <div className={mobileTab === 'signature' ? 'block' : 'hidden lg:block'}>
          <AssetEditorCard
            examId={selectedExam}
            examName={exam.name}
            spec={exam.signature}
            kind="signature"
            settings={signState.settings}
            onSettingsChange={(settings) => setSignState((prev) => ({ ...prev, settings }))}
            onResetSettings={() =>
              setSignState((prev) => ({
                ...prev,
                settings: createDefaultSettings(selectedExam, 'signature'),
              }))
            }
            sourceFile={signState.file}
            sourceImage={signState.image}
            sourcePreviewUrl={signState.previewUrl}
            processed={signState.processed}
            onSourceChange={(file, image, previewUrl) =>
              setSignState((prev) => ({ ...prev, file, image, previewUrl }))
            }
            onProcessedChange={(processed) =>
              setSignState((prev) => ({ ...prev, processed }))
            }
            onSaveToHistory={(asset) => onSaveAsset(selectedExam, 'signature', asset)}
          />
        </div>
      </div>

      <p className="font-label text-label-sm text-light-on-surface-variant text-center px-gutter-sm">
        All cropping, resizing, and PDF generation run directly on your device. No files leave your browser.
      </p>
    </main>
  );
}
