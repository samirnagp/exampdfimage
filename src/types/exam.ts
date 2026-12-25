export type ExamId = 'ibps' | 'upsc' | 'ssc';

export type AssetKind = 'photo' | 'signature';

export type FitMode = 'cover' | 'contain' | 'stretch';

export type OutputFormat = 'image/jpeg' | 'image/png';

export type AppView = 'home' | 'upload' | 'downloads';

export interface AssetSpec {
  kind: AssetKind;
  label: string;
  width: number;
  height: number;
  minKB: number;
  maxKB: number;
  aspectNote: string;
  guidelines: string[];
  altSizes?: Array<{ label: string; width: number; height: number }>;
}

export interface ExamConfig {
  id: ExamId;
  name: string;
  fullName: string;
  summaryRange: string;
  disclaimerNote: string;
  photo: AssetSpec;
  signature: AssetSpec;
}

export interface EditSettings {
  width: number;
  height: number;
  minKB: number;
  maxKB: number;
  fitMode: FitMode;
  format: OutputFormat;
  zoom: number;
  panX: number; // -100 to 100
  panY: number; // -100 to 100
  rotation: number; // 0, 90, 180, 270
  brightness: number; // 50 to 150
  contrast: number; // 50 to 200
  whitenPaper: boolean; // Signature cleanup
  threshold: number; // 110 to 240
  addDateStamp: boolean;
  stampName: string;
  stampDate: string;
}

export interface ProcessedAsset {
  blob: Blob;
  dataUrl: string;
  width: number;
  height: number;
  sizeBytes: number;
  sizeKB: number;
  qualityUsed: number;
  format: OutputFormat;
  paddedToMin: boolean;
  withinLimit: boolean;
  limitStatus: 'ok' | 'under' | 'over';
  filename: string;
}

export interface SavedDownload {
  id: string;
  examId: ExamId;
  examName: string;
  kind: AssetKind;
  filename: string;
  width: number;
  height: number;
  sizeBytes: number;
  sizeKB: number;
  format: OutputFormat;
  createdAt: number;
  dataUrl: string;
}
