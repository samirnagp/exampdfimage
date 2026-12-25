import { useEffect, useRef, useState, type DragEvent, type PointerEvent } from 'react';
import {
  AlertCircle,
  BookmarkCheck,
  Camera,
  Check,
  CheckCircle2,
  ChevronDown,
  ChevronUp,
  Download,
  FileText,
  Move,
  PenTool,
  RotateCcw,
  RotateCw,
  SlidersHorizontal,
  Trash2,
  Upload,
} from 'lucide-react';
import {
  ensureJpegBytes,
  loadImageFromFile,
  processImage,
  triggerBlobDownload,
} from '@/src/lib/imageProcessor';
import { buildExamPdfBlob } from '@/src/lib/pdfBuilder';
import type {
  AssetKind,
  AssetSpec,
  EditSettings,
  ExamId,
  FitMode,
  OutputFormat,
  ProcessedAsset,
} from '@/src/types/exam';

interface AssetEditorCardProps {
  examId: ExamId;
  examName: string;
  spec: AssetSpec;
  kind: AssetKind;
  settings: EditSettings;
  onSettingsChange: (next: EditSettings) => void;
  onResetSettings: () => void;
  sourceFile: File | null;
  sourceImage: HTMLImageElement | null;
  sourcePreviewUrl: string | null;
  processed: ProcessedAsset | null;
  onSourceChange: (file: File | null, img: HTMLImageElement | null, previewUrl: string | null) => void;
  onProcessedChange: (asset: ProcessedAsset | null) => void;
  onSaveToHistory: (asset: ProcessedAsset) => Promise<void>;
}

export function AssetEditorCard({
  examId,
  examName,
  spec,
  kind,
  settings,
  onSettingsChange,
  onResetSettings,
  sourceFile,
  sourceImage,
  sourcePreviewUrl,
  processed,
  onSourceChange,
  onProcessedChange,
  onSaveToHistory,
}: AssetEditorCardProps) {
  const fileInputRef = useRef<HTMLInputElement>(null);
  const [isDraggingFile, setIsDraggingFile] = useState(false);
  const [errorMsg, setErrorMsg] = useState<string | null>(null);
  const [isProcessing, setIsProcessing] = useState(false);
  const [showOriginal, setShowOriginal] = useState(false);
  const [showCustomSpec, setShowCustomSpec] = useState(false);
  const [showStampOptions, setShowStampOptions] = useState(settings.addDateStamp);
  const [savedNotice, setSavedNotice] = useState<string | null>(null);
  const [showGuidelines, setShowGuidelines] = useState(false);

  // Pointer drag state for panning inside preview
  const dragOriginRef = useRef<{
    x: number;
    y: number;
    panX: number;
    panY: number;
    rectW: number;
    rectH: number;
  } | null>(null);

  // Reprocess whenever sourceImage or settings change
  useEffect(() => {
    if (!sourceImage) {
      onProcessedChange(null);
      return;
    }

    let cancelled = false;
    setIsProcessing(true);
    setErrorMsg(null);

    const timer = window.setTimeout(() => {
      processImage(sourceImage, examId, kind, settings)
        .then((result) => {
          if (!cancelled) {
            onProcessedChange(result);
            setIsProcessing(false);
          }
        })
        .catch((err) => {
          if (!cancelled) {
            setErrorMsg(err instanceof Error ? err.message : 'Failed to process image.');
            setIsProcessing(false);
          }
        });
    }, 70);

    return () => {
      cancelled = true;
      window.clearTimeout(timer);
    };
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [sourceImage, examId, kind, settings]);

  const handleFile = async (file: File | undefined | null) => {
    if (!file) return;
    if (!file.type.startsWith('image/')) {
      setErrorMsg('Please select a valid image file (JPG, PNG, or WebP).');
      return;
    }
    if (file.size > 25 * 1024 * 1024) {
      setErrorMsg('File is larger than 25 MB. Please choose a smaller image.');
      return;
    }
    setErrorMsg(null);
    try {
      const { image } = await loadImageFromFile(file);
      if (sourcePreviewUrl) {
        URL.revokeObjectURL(sourcePreviewUrl);
      }
      const nextUrl = URL.createObjectURL(file);
      onSourceChange(file, image, nextUrl);
      setShowOriginal(false);
    } catch (err) {
      setErrorMsg(err instanceof Error ? err.message : 'Could not open image.');
    }
  };

  const handleDrop = (e: DragEvent<HTMLDivElement>) => {
    e.preventDefault();
    setIsDraggingFile(false);
    const file = e.dataTransfer.files?.[0];
    void handleFile(file);
  };

  const handleClear = () => {
    if (sourcePreviewUrl) {
      URL.revokeObjectURL(sourcePreviewUrl);
    }
    onSourceChange(null, null, null);
    onProcessedChange(null);
    setErrorMsg(null);
    setShowOriginal(false);
    if (fileInputRef.current) fileInputRef.current.value = '';
  };

  const flashNotice = (msg: string) => {
    setSavedNotice(msg);
    window.setTimeout(() => {
      setSavedNotice((cur) => (cur === msg ? null : cur));
    }, 2200);
  };

  const handleDownloadImage = async () => {
    if (!processed) return;
    triggerBlobDownload(processed.blob, processed.filename);
    await onSaveToHistory(processed);
    flashNotice('Downloaded & saved');
  };

  const handleSaveOnly = async () => {
    if (!processed) return;
    await onSaveToHistory(processed);
    flashNotice('Saved to Downloads');
  };

  const handleDownloadPdf = async () => {
    if (!processed) return;
    try {
      const jpegBytes = await ensureJpegBytes(processed.dataUrl, processed.width, processed.height);
      const extLabel = processed.format === 'image/png' ? 'PNG' : 'JPG';
      const pdfBlob = buildExamPdfBlob(
        `${examName} — ${spec.label}`,
        `Prepared on-device · ${processed.width} × ${processed.height} px · ${processed.sizeKB} KB · ${extLabel}`,
        [
          {
            label: `${examName} ${spec.label}`,
            sublabel: `${processed.width} × ${processed.height} px  |  ${processed.sizeKB} KB`,
            jpegBytes,
            pixelWidth: processed.width,
            pixelHeight: processed.height,
          },
        ]
      );
      const pdfFilename = processed.filename.replace(/\.(jpg|jpeg|png)$/i, '.pdf');
      triggerBlobDownload(pdfBlob, pdfFilename);
      await onSaveToHistory(processed);
      flashNotice('PDF downloaded');
    } catch {
      setErrorMsg('Could not generate PDF. Try downloading the image instead.');
    }
  };

  // Drag-to-pan pointer handlers on preview frame
  const handlePointerDown = (e: PointerEvent<HTMLDivElement>) => {
    if (showOriginal || !sourceImage) return;
    const rect = e.currentTarget.getBoundingClientRect();
    e.currentTarget.setPointerCapture(e.pointerId);
    dragOriginRef.current = {
      x: e.clientX,
      y: e.clientY,
      panX: settings.panX,
      panY: settings.panY,
      rectW: rect.width || 200,
      rectH: rect.height || 200,
    };
  };

  const handlePointerMove = (e: PointerEvent<HTMLDivElement>) => {
    const origin = dragOriginRef.current;
    if (!origin) return;
    const dx = e.clientX - origin.x;
    const dy = e.clientY - origin.y;
    const nextPanX = Math.max(-100, Math.min(100, Math.round(origin.panX - (dx / origin.rectW) * 180)));
    const nextPanY = Math.max(-100, Math.min(100, Math.round(origin.panY - (dy / origin.rectH) * 180)));
    onSettingsChange({ ...settings, panX: nextPanX, panY: nextPanY });
  };

  const handlePointerUp = () => {
    dragOriginRef.current = null;
  };

  const isSignature = kind === 'signature';
  const HeaderIcon = isSignature ? PenTool : Camera;
  const formatExt = settings.format === 'image/png' ? 'PNG' : 'JPG';
  const previewAspect = `${Math.max(40, settings.width)} / ${Math.max(40, settings.height)}`;

  return (
    <section
      aria-label={`${examName} ${spec.label} editor`}
      className="bg-light-surface-container-lowest rounded-lg border border-light-outline-variant p-gutter-lg md:p-5 flex flex-col gap-gutter-lg"
    >
      {/* Card Header */}
      <div className="flex items-start justify-between gap-gutter-md">
        <div className="flex items-start gap-gutter-md min-w-0">
          <span className="w-10 h-10 shrink-0 rounded-md bg-light-surface-container-low text-light-primary flex items-center justify-center">
            <HeaderIcon className="w-5 h-5" strokeWidth={2} aria-hidden="true" />
          </span>
          <div className="min-w-0">
            <h2 className="font-headline text-title-lg text-light-on-surface leading-tight">
              {spec.label}
            </h2>
            <p className="font-mono text-mono-sm text-light-on-surface-variant tabular-nums mt-0.5">
              {settings.width}×{settings.height} px · {settings.minKB}–{settings.maxKB} KB · {formatExt}
            </p>
          </div>
        </div>

        <button
          type="button"
          onClick={() => setShowGuidelines((v) => !v)}
          className="min-h-[36px] px-2.5 rounded-md text-label-md text-light-primary hover:bg-light-surface-container-low inline-flex items-center gap-1 whitespace-nowrap shrink-0 transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-accent-orange"
        >
          <span>Rules</span>
          {showGuidelines ? (
            <ChevronUp className="w-3.5 h-3.5" aria-hidden="true" />
          ) : (
            <ChevronDown className="w-3.5 h-3.5" aria-hidden="true" />
          )}
        </button>
      </div>

      {showGuidelines && (
        <ul className="bg-light-surface-container-low rounded-md px-3.5 py-3 text-body-md text-light-on-surface-variant space-y-1.5 list-disc list-inside">
          {spec.guidelines.map((rule) => (
            <li key={rule} className="leading-snug">
              {rule}
            </li>
          ))}
        </ul>
      )}

      {/* Hidden File Input */}
      <input
        ref={fileInputRef}
        type="file"
        accept="image/*"
        onChange={(e) => void handleFile(e.target.files?.[0])}
        className="sr-only"
        aria-label={`Upload ${spec.label}`}
      />

      {errorMsg && (
        <div
          role="alert"
          className="flex items-start gap-2 rounded-md bg-light-error-container text-light-on-error-container px-3 py-2.5 text-body-md"
        >
          <AlertCircle className="w-4 h-4 shrink-0 mt-0.5" aria-hidden="true" />
          <span>{errorMsg}</span>
        </div>
      )}

      {/* Upload Dropzone OR Live Workspace */}
      {!sourceImage ? (
        <div
          role="button"
          tabIndex={0}
          onClick={() => fileInputRef.current?.click()}
          onKeyDown={(e) => {
            if (e.key === 'Enter' || e.key === ' ') {
              e.preventDefault();
              fileInputRef.current?.click();
            }
          }}
          onDragOver={(e) => {
            e.preventDefault();
            setIsDraggingFile(true);
          }}
          onDragLeave={() => setIsDraggingFile(false)}
          onDrop={handleDrop}
          className={`min-h-[210px] rounded-lg border-2 border-dashed p-6 flex flex-col items-center justify-center gap-3 text-center cursor-pointer transition-colors duration-state-change focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-accent-orange focus-visible:ring-offset-2 ${
            isDraggingFile
              ? 'border-accent-orange bg-accent-orange-soft'
              : 'border-light-outline-variant bg-light-surface hover:bg-light-surface-container-low'
          }`}
        >
          <span className="w-12 h-12 rounded-full bg-light-surface-container text-light-primary flex items-center justify-center">
            <Upload className="w-5 h-5" strokeWidth={2.1} aria-hidden="true" />
          </span>
          <div className="space-y-1">
            <p className="font-title text-title-md text-light-on-surface">
              Tap to upload {spec.label.toLowerCase()}
            </p>
            <p className="text-body-md text-light-on-surface-variant">
              JPG, PNG, or WebP · {spec.aspectNote}
            </p>
          </div>
          <span className="mt-1 inline-flex items-center gap-1.5 px-4 py-2 rounded-md bg-light-surface-container-lowest border border-light-outline-variant text-label-md text-light-on-surface">
            Choose image
          </span>
        </div>
      ) : (
        <>
          {/* Preview Frame */}
          <div className="flex flex-col gap-2.5">
            <div className="flex items-center justify-between gap-2 text-label-md text-light-on-surface-variant">
              <div className="inline-flex items-center gap-1.5">
                <Move className="w-3.5 h-3.5 shrink-0" aria-hidden="true" />
                <span>{showOriginal ? 'Original photo' : 'Drag image to reposition'}</span>
              </div>
              <div className="inline-flex items-center gap-1 bg-light-surface-container-low p-0.5 rounded-md">
                <button
                  type="button"
                  onClick={() => setShowOriginal(false)}
                  className={`px-2.5 py-1 rounded-sm text-label-sm whitespace-nowrap transition-colors ${
                    !showOriginal
                      ? 'bg-light-surface-container-lowest text-light-on-surface shadow-sm'
                      : 'text-light-on-surface-variant hover:text-light-on-surface'
                  }`}
                >
                  Output
                </button>
                <button
                  type="button"
                  onClick={() => setShowOriginal(true)}
                  className={`px-2.5 py-1 rounded-sm text-label-sm whitespace-nowrap transition-colors ${
                    showOriginal
                      ? 'bg-light-surface-container-lowest text-light-on-surface shadow-sm'
                      : 'text-light-on-surface-variant hover:text-light-on-surface'
                  }`}
                >
                  Original
                </button>
              </div>
            </div>

            <div className="bg-light-surface-container-low rounded-lg p-4 flex items-center justify-center min-h-[190px]">
              <div
                onPointerDown={handlePointerDown}
                onPointerMove={handlePointerMove}
                onPointerUp={handlePointerUp}
                onPointerCancel={handlePointerUp}
                style={{ aspectRatio: showOriginal ? undefined : previewAspect }}
                className={`relative overflow-hidden bg-white shadow-[0_2px_10px_rgba(11,28,48,0.10)] select-none ${
                  isSignature ? 'w-full max-w-[340px] max-h-[210px]' : 'w-full max-w-[230px] max-h-[270px]'
                } ${!showOriginal ? 'cursor-grab active:cursor-grabbing touch-none' : ''}`}
              >
                <img
                  src={showOriginal ? sourcePreviewUrl ?? undefined : processed?.dataUrl ?? sourcePreviewUrl ?? undefined}
                  alt={showOriginal ? `Original ${spec.label}` : `Resized ${examName} ${spec.label} preview`}
                  draggable={false}
                  className={`w-full h-full ${showOriginal ? 'object-contain max-h-[250px]' : 'object-fill'} ${
                    isProcessing ? 'opacity-70' : 'opacity-100'
                  } transition-opacity duration-150`}
                />
              </div>
            </div>

            {/* Live Spec & Validation Readout */}
            {processed && (
              <div className="flex flex-wrap items-center justify-between gap-2 pt-1 text-body-md">
                <div className="flex items-center gap-1.5 font-mono text-mono-sm tabular-nums text-light-on-surface">
                  <span>{processed.width}×{processed.height} px</span>
                  <span aria-hidden="true" className="text-light-outline">·</span>
                  <span>{processed.sizeKB.toFixed(1)} KB</span>
                  <span aria-hidden="true" className="text-light-outline">·</span>
                  <span>{processed.format === 'image/png' ? 'PNG' : 'JPG'}</span>
                </div>

                {processed.limitStatus === 'ok' ? (
                  <span className="inline-flex items-center gap-1 text-label-md text-light-success">
                    <CheckCircle2 className="w-4 h-4 shrink-0" aria-hidden="true" />
                    <span>Within {settings.minKB}–{settings.maxKB} KB</span>
                  </span>
                ) : processed.limitStatus === 'under' ? (
                  <span className="inline-flex items-center gap-1 text-label-md text-light-error">
                    <AlertCircle className="w-4 h-4 shrink-0" aria-hidden="true" />
                    <span>Below {settings.minKB} KB</span>
                  </span>
                ) : (
                  <span className="inline-flex items-center gap-1 text-label-md text-light-error">
                    <AlertCircle className="w-4 h-4 shrink-0" aria-hidden="true" />
                    <span>Above {settings.maxKB} KB</span>
                  </span>
                )}
              </div>
            )}

            {processed?.paddedToMin && (
              <p className="text-label-sm text-light-on-surface-variant">
                Safely padded metadata bytes so this crisp {formatExt} clears the {settings.minKB} KB minimum without losing sharpness.
              </p>
            )}

            {processed?.limitStatus === 'over' && settings.format === 'image/png' && (
              <p className="text-label-sm text-light-error">
                PNG files are larger than JPG. Switch to JPG under Custom size to hit {settings.maxKB} KB.
              </p>
            )}
          </div>

          {/* Primary Actions */}
          <div className="flex flex-wrap items-center gap-2">
            <button
              type="button"
              onClick={() => void handleDownloadImage()}
              disabled={!processed}
              className="flex-1 min-w-[140px] min-h-[46px] px-4 rounded-md bg-accent-orange hover:bg-accent-orange-hover disabled:opacity-50 text-on-accent-orange font-label text-label-lg inline-flex items-center justify-center gap-2 whitespace-nowrap transition-colors duration-state-change focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-accent-orange focus-visible:ring-offset-2"
            >
              <Download className="w-4 h-4 shrink-0" strokeWidth={2.2} aria-hidden="true" />
              <span>Download {formatExt}</span>
            </button>
            <button
              type="button"
              onClick={() => void handleDownloadPdf()}
              disabled={!processed}
              className="min-h-[46px] px-3.5 rounded-md bg-light-surface-container-low hover:bg-light-surface-container border border-light-outline-variant text-light-primary font-label text-label-md inline-flex items-center justify-center gap-1.5 whitespace-nowrap transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-accent-orange"
            >
              <FileText className="w-4 h-4 shrink-0" aria-hidden="true" />
              <span>PDF</span>
            </button>
            <button
              type="button"
              onClick={() => void handleSaveOnly()}
              disabled={!processed}
              aria-label={`Save ${spec.label} to Downloads`}
              className="min-h-[46px] min-w-[46px] px-3 rounded-md bg-light-surface-container-lowest hover:bg-light-surface-container-low border border-light-outline-variant text-light-on-surface inline-flex items-center justify-center transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-accent-orange"
              title="Save to Downloads tab"
            >
              {savedNotice ? (
                <Check className="w-4 h-4 text-light-success" aria-hidden="true" />
              ) : (
                <BookmarkCheck className="w-4 h-4" aria-hidden="true" />
              )}
            </button>
          </div>

          {savedNotice && (
            <p role="status" className="text-label-md text-light-success -mt-1 inline-flex items-center gap-1.5">
              <CheckCircle2 className="w-3.5 h-3.5 shrink-0" aria-hidden="true" />
              <span>{savedNotice}</span>
            </p>
          )}

          {/* Replace / Reset / Remove quick row */}
          <div className="flex items-center justify-between gap-2 pt-2 border-t border-light-outline-variant/60 text-label-md">
            <button
              type="button"
              onClick={() => fileInputRef.current?.click()}
              className="min-h-[38px] px-2 -ml-2 rounded-md text-light-primary hover:bg-light-surface-container-low inline-flex items-center gap-1.5 whitespace-nowrap transition-colors"
            >
              <Upload className="w-3.5 h-3.5" aria-hidden="true" />
              <span>Replace</span>
            </button>

            <div className="flex items-center gap-1">
              <button
                type="button"
                onClick={onResetSettings}
                className="min-h-[38px] px-2.5 rounded-md text-light-on-surface-variant hover:bg-light-surface-container-low hover:text-light-on-surface inline-flex items-center gap-1 whitespace-nowrap transition-colors"
              >
                <RotateCcw className="w-3.5 h-3.5" aria-hidden="true" />
                <span>Reset</span>
              </button>
              <button
                type="button"
                onClick={handleClear}
                aria-label={`Remove ${spec.label}`}
                className="min-h-[38px] px-2.5 rounded-md text-light-error hover:bg-light-error-container/50 inline-flex items-center gap-1 whitespace-nowrap transition-colors"
              >
                <Trash2 className="w-3.5 h-3.5" aria-hidden="true" />
                <span>Remove</span>
              </button>
            </div>
          </div>

          {/* Core Crop & Rotation Controls */}
          <div className="flex flex-col gap-4 pt-3 border-t border-light-outline-variant/60">
            <div className="flex flex-wrap items-center justify-between gap-2">
              <div className="inline-flex items-center gap-1 p-1 bg-light-surface-container-low rounded-md" role="group" aria-label="Fit mode">
                {(['cover', 'contain', 'stretch'] as FitMode[]).map((mode) => (
                  <button
                    key={mode}
                    type="button"
                    onClick={() => onSettingsChange({ ...settings, fitMode: mode })}
                    className={`min-h-[34px] px-2.5 rounded-sm text-label-sm capitalize whitespace-nowrap transition-colors ${
                      settings.fitMode === mode
                        ? 'bg-light-surface-container-lowest text-light-on-surface shadow-sm'
                        : 'text-light-on-surface-variant hover:text-light-on-surface'
                    }`}
                  >
                    {mode}
                  </button>
                ))}
              </div>

              <div className="inline-flex items-center gap-1">
                <button
                  type="button"
                  onClick={() =>
                    onSettingsChange({ ...settings, rotation: (settings.rotation + 270) % 360 })
                  }
                  className="min-h-[36px] min-w-[36px] rounded-md border border-light-outline-variant bg-light-surface-container-lowest hover:bg-light-surface-container-low text-light-on-surface inline-flex items-center justify-center transition-colors"
                  aria-label="Rotate left 90 degrees"
                  title="Rotate left"
                >
                  <RotateCcw className="w-4 h-4" aria-hidden="true" />
                </button>
                <button
                  type="button"
                  onClick={() =>
                    onSettingsChange({ ...settings, rotation: (settings.rotation + 90) % 360 })
                  }
                  className="min-h-[36px] min-w-[36px] rounded-md border border-light-outline-variant bg-light-surface-container-lowest hover:bg-light-surface-container-low text-light-on-surface inline-flex items-center justify-center transition-colors"
                  aria-label="Rotate right 90 degrees"
                  title="Rotate right"
                >
                  <RotateCw className="w-4 h-4" aria-hidden="true" />
                </button>
              </div>
            </div>

            {/* Zoom slider */}
            <label className="flex flex-col gap-1.5">
              <div className="flex items-center justify-between text-label-md">
                <span className="text-light-on-surface">Zoom</span>
                <span className="font-mono text-mono-sm tabular-nums text-light-on-surface-variant">
                  {settings.zoom.toFixed(2)}×
                </span>
              </div>
              <input
                type="range"
                min={1}
                max={2.5}
                step={0.05}
                value={settings.zoom}
                onChange={(e) => onSettingsChange({ ...settings, zoom: Number(e.target.value) })}
                className="easypdf-range"
              />
            </label>

            {/* Signature-specific Cleanup Controls */}
            {isSignature ? (
              <div className="flex flex-col gap-3">
                <label className="flex items-center justify-between gap-3 cursor-pointer min-h-[40px]">
                  <div>
                    <span className="block font-label text-label-lg text-light-on-surface">
                      Whiten paper background
                    </span>
                    <span className="block text-label-sm text-light-on-surface-variant">
                      Removes gray shadows and darkens ink strokes
                    </span>
                  </div>
                  <button
                    type="button"
                    role="switch"
                    aria-checked={settings.whitenPaper}
                    onClick={() =>
                      onSettingsChange({ ...settings, whitenPaper: !settings.whitenPaper })
                    }
                    className={`w-11 h-6 rounded-full shrink-0 p-0.5 transition-colors focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-accent-orange focus-visible:ring-offset-2 ${
                      settings.whitenPaper ? 'bg-accent-orange' : 'bg-light-outline-variant'
                    }`}
                  >
                    <span
                      className={`block w-5 h-5 rounded-full bg-white shadow transition-transform ${
                        settings.whitenPaper ? 'translate-x-5' : 'translate-x-0'
                      }`}
                    />
                  </button>
                </label>

                {settings.whitenPaper && (
                  <label className="flex flex-col gap-1.5">
                    <div className="flex items-center justify-between text-label-md">
                      <span className="text-light-on-surface">Paper cleanup level</span>
                      <span className="font-mono text-mono-sm tabular-nums text-light-on-surface-variant">
                        {settings.threshold}
                      </span>
                    </div>
                    <input
                      type="range"
                      min={115}
                      max={238}
                      step={2}
                      value={settings.threshold}
                      onChange={(e) =>
                        onSettingsChange({ ...settings, threshold: Number(e.target.value) })
                      }
                      className="easypdf-range"
                    />
                  </label>
                )}

                <label className="flex flex-col gap-1.5">
                  <div className="flex items-center justify-between text-label-md">
                    <span className="text-light-on-surface">Ink contrast</span>
                    <span className="font-mono text-mono-sm tabular-nums text-light-on-surface-variant">
                      {settings.contrast}%
                    </span>
                  </div>
                  <input
                    type="range"
                    min={70}
                    max={190}
                    step={5}
                    value={settings.contrast}
                    onChange={(e) =>
                      onSettingsChange({ ...settings, contrast: Number(e.target.value) })
                    }
                    className="easypdf-range"
                  />
                </label>
              </div>
            ) : (
              /* Photo-specific Tone + Optional Name/Date Stamp */
              <div className="flex flex-col gap-3">
                <div className="grid grid-cols-2 gap-3">
                  <label className="flex flex-col gap-1.5">
                    <div className="flex items-center justify-between text-label-md">
                      <span className="text-light-on-surface">Brightness</span>
                      <span className="font-mono text-mono-sm tabular-nums text-light-on-surface-variant">
                        {settings.brightness}%
                      </span>
                    </div>
                    <input
                      type="range"
                      min={65}
                      max={140}
                      step={2}
                      value={settings.brightness}
                      onChange={(e) =>
                        onSettingsChange({ ...settings, brightness: Number(e.target.value) })
                      }
                      className="easypdf-range"
                    />
                  </label>

                  <label className="flex flex-col gap-1.5">
                    <div className="flex items-center justify-between text-label-md">
                      <span className="text-light-on-surface">Contrast</span>
                      <span className="font-mono text-mono-sm tabular-nums text-light-on-surface-variant">
                        {settings.contrast}%
                      </span>
                    </div>
                    <input
                      type="range"
                      min={65}
                      max={150}
                      step={2}
                      value={settings.contrast}
                      onChange={(e) =>
                        onSettingsChange({ ...settings, contrast: Number(e.target.value) })
                      }
                      className="easypdf-range"
                    />
                  </label>
                </div>

                {/* Optional Name & Date on Photo */}
                <div className="pt-1">
                  <button
                    type="button"
                    onClick={() => {
                      const next = !showStampOptions;
                      setShowStampOptions(next);
                      onSettingsChange({ ...settings, addDateStamp: next });
                    }}
                    className="w-full min-h-[40px] flex items-center justify-between text-left text-label-md text-light-on-surface hover:text-accent-orange transition-colors"
                  >
                    <span>Add name &amp; date strip on photo (optional)</span>
                    <span className="font-mono text-mono-sm text-light-primary">
                      {settings.addDateStamp ? 'On' : 'Off'}
                    </span>
                  </button>

                  {showStampOptions && (
                    <div className="grid grid-cols-1 sm:grid-cols-2 gap-2.5 pt-2">
                      <label className="flex flex-col gap-1 text-label-sm text-light-on-surface-variant">
                        Candidate name
                        <input
                          type="text"
                          placeholder="e.g. R. SHARMA"
                          value={settings.stampName}
                          onChange={(e) =>
                            onSettingsChange({ ...settings, stampName: e.target.value })
                          }
                          className="h-10 px-3 rounded-md border border-light-outline-variant bg-light-surface text-body-md text-light-on-surface focus:outline-none focus:ring-2 focus:ring-accent-orange"
                        />
                      </label>
                      <label className="flex flex-col gap-1 text-label-sm text-light-on-surface-variant">
                        Date of photo
                        <input
                          type="text"
                          placeholder="DD-MM-YYYY"
                          value={settings.stampDate}
                          onChange={(e) =>
                            onSettingsChange({ ...settings, stampDate: e.target.value })
                          }
                          className="h-10 px-3 rounded-md border border-light-outline-variant bg-light-surface font-mono text-mono-sm text-light-on-surface focus:outline-none focus:ring-2 focus:ring-accent-orange"
                        />
                      </label>
                    </div>
                  )}
                </div>
              </div>
            )}
          </div>
        </>
      )}

      {/* Collapsible Custom Size & KB Limits */}
      <div className="pt-2 border-t border-light-outline-variant/60">
        <button
          type="button"
          onClick={() => setShowCustomSpec((v) => !v)}
          className="w-full min-h-[38px] flex items-center justify-between gap-2 text-label-md text-light-on-surface-variant hover:text-light-on-surface transition-colors"
        >
          <span className="inline-flex items-center gap-1.5">
            <SlidersHorizontal className="w-3.5 h-3.5" aria-hidden="true" />
            <span>Custom size &amp; KB limits</span>
          </span>
          {showCustomSpec ? (
            <ChevronUp className="w-4 h-4" aria-hidden="true" />
          ) : (
            <ChevronDown className="w-4 h-4" aria-hidden="true" />
          )}
        </button>

        {showCustomSpec && (
          <div className="pt-3 flex flex-col gap-3">
            {spec.altSizes && spec.altSizes.length > 0 && (
              <div className="flex flex-wrap gap-1.5">
                {spec.altSizes.map((preset) => {
                  const isMatch =
                    settings.width === preset.width && settings.height === preset.height;
                  return (
                    <button
                      key={preset.label}
                      type="button"
                      onClick={() =>
                        onSettingsChange({
                          ...settings,
                          width: preset.width,
                          height: preset.height,
                        })
                      }
                      className={`min-h-[34px] px-2.5 rounded-md border text-label-sm whitespace-nowrap transition-colors ${
                        isMatch
                          ? 'bg-light-surface-container border-light-primary text-light-primary'
                          : 'bg-light-surface border-light-outline-variant text-light-on-surface-variant hover:text-light-on-surface'
                      }`}
                    >
                      {preset.label}
                    </button>
                  );
                })}
              </div>
            )}

            <div className="grid grid-cols-2 sm:grid-cols-4 gap-2.5">
              <label className="flex flex-col gap-1 text-label-sm text-light-on-surface-variant">
                Width (px)
                <input
                  type="number"
                  min={50}
                  max={2000}
                  value={settings.width}
                  onChange={(e) =>
                    onSettingsChange({
                      ...settings,
                      width: Math.max(50, Math.min(2000, Number(e.target.value) || spec.width)),
                    })
                  }
                  className="h-10 px-2.5 rounded-md border border-light-outline-variant bg-light-surface font-mono text-mono-sm tabular-nums text-light-on-surface focus:outline-none focus:ring-2 focus:ring-accent-orange"
                />
              </label>

              <label className="flex flex-col gap-1 text-label-sm text-light-on-surface-variant">
                Height (px)
                <input
                  type="number"
                  min={32}
                  max={2000}
                  value={settings.height}
                  onChange={(e) =>
                    onSettingsChange({
                      ...settings,
                      height: Math.max(32, Math.min(2000, Number(e.target.value) || spec.height)),
                    })
                  }
                  className="h-10 px-2.5 rounded-md border border-light-outline-variant bg-light-surface font-mono text-mono-sm tabular-nums text-light-on-surface focus:outline-none focus:ring-2 focus:ring-accent-orange"
                />
              </label>

              <label className="flex flex-col gap-1 text-label-sm text-light-on-surface-variant">
                Min (KB)
                <input
                  type="number"
                  min={1}
                  max={500}
                  value={settings.minKB}
                  onChange={(e) =>
                    onSettingsChange({
                      ...settings,
                      minKB: Math.max(1, Math.min(500, Number(e.target.value) || 1)),
                    })
                  }
                  className="h-10 px-2.5 rounded-md border border-light-outline-variant bg-light-surface font-mono text-mono-sm tabular-nums text-light-on-surface focus:outline-none focus:ring-2 focus:ring-accent-orange"
                />
              </label>

              <label className="flex flex-col gap-1 text-label-sm text-light-on-surface-variant">
                Max (KB)
                <input
                  type="number"
                  min={5}
                  max={2000}
                  value={settings.maxKB}
                  onChange={(e) =>
                    onSettingsChange({
                      ...settings,
                      maxKB: Math.max(5, Math.min(2000, Number(e.target.value) || 50)),
                    })
                  }
                  className="h-10 px-2.5 rounded-md border border-light-outline-variant bg-light-surface font-mono text-mono-sm tabular-nums text-light-on-surface focus:outline-none focus:ring-2 focus:ring-accent-orange"
                />
              </label>
            </div>

            <div className="flex items-center justify-between gap-2 pt-1">
              <span className="text-label-sm text-light-on-surface-variant">Output format</span>
              <div className="inline-flex items-center gap-1 p-1 bg-light-surface-container-low rounded-md">
                {(
                  [
                    { value: 'image/jpeg', label: 'JPG' },
                    { value: 'image/png', label: 'PNG' },
                  ] as Array<{ value: OutputFormat; label: string }>
                ).map((opt) => (
                  <button
                    key={opt.value}
                    type="button"
                    onClick={() => onSettingsChange({ ...settings, format: opt.value })}
                    className={`min-h-[32px] px-3 rounded-sm text-label-sm transition-colors ${
                      settings.format === opt.value
                        ? 'bg-light-surface-container-lowest text-light-on-surface shadow-sm'
                        : 'text-light-on-surface-variant hover:text-light-on-surface'
                    }`}
                  >
                    {opt.label}
                  </button>
                ))}
              </div>
            </div>
          </div>
        )}
      </div>
    </section>
  );
}
