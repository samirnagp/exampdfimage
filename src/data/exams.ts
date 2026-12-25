import type { EditSettings, ExamConfig, ExamId } from '@/src/types/exam';

export const EXAM_LIST: ExamConfig[] = [
  {
    id: 'ibps',
    name: 'IBPS',
    fullName: 'Institute of Banking Personnel Selection',
    summaryRange: 'Photo & Sign · 10–50 KB',
    disclaimerNote: 'Standard IBPS PO / Clerk / RRB dimensions. Verify exact limits in your current notification.',
    photo: {
      kind: 'photo',
      label: 'Photograph',
      width: 200,
      height: 230,
      minKB: 20,
      maxKB: 50,
      aspectNote: '4.5 cm × 3.5 cm portrait',
      guidelines: [
        'Recent color passport photo on a plain light background',
        'Face centered, looking straight without dark glasses or cap',
        'JPEG format strictly between 20 KB and 50 KB',
      ],
      altSizes: [
        { label: '200 × 230 px (Default)', width: 200, height: 230 },
        { label: '350 × 400 px (Hi-res)', width: 350, height: 400 },
      ],
    },
    signature: {
      kind: 'signature',
      label: 'Signature',
      width: 140,
      height: 60,
      minKB: 10,
      maxKB: 20,
      aspectNote: 'Wide landscape strip',
      guidelines: [
        'Sign on plain white paper using a black ink pen',
        'Signature in all CAPITAL letters is usually rejected',
        'JPEG format strictly between 10 KB and 20 KB',
      ],
      altSizes: [
        { label: '140 × 60 px (Default)', width: 140, height: 60 },
        { label: '280 × 120 px (2× crisp)', width: 280, height: 120 },
      ],
    },
  },
  {
    id: 'upsc',
    name: 'UPSC',
    fullName: 'Union Public Service Commission',
    summaryRange: 'Photo & Sign · 20–200 KB',
    disclaimerNote: 'Standard UPSC OTR photo & signature presets. Check your exam notification for any new rules.',
    photo: {
      kind: 'photo',
      label: 'Photograph',
      width: 350,
      height: 350,
      minKB: 20,
      maxKB: 200,
      aspectNote: '1:1 square (350–1000 px)',
      guidelines: [
        'Plain white background with 3/4 of the frame showing your face',
        'Optional name & date stamp available below if required',
        'JPEG format between 20 KB and 200 KB',
      ],
      altSizes: [
        { label: '350 × 350 px (Min square)', width: 350, height: 350 },
        { label: '550 × 550 px (Sharp square)', width: 550, height: 550 },
        { label: '350 × 450 px (Passport)', width: 350, height: 450 },
      ],
    },
    signature: {
      kind: 'signature',
      label: 'Signature',
      width: 350,
      height: 350,
      minKB: 20,
      maxKB: 200,
      aspectNote: '1:1 square or wide crop',
      guidelines: [
        'Clear dark ink signature on unlined white paper',
        'Keep margins even so strokes are not clipped',
        'JPEG format between 20 KB and 200 KB',
      ],
      altSizes: [
        { label: '350 × 350 px (Square)', width: 350, height: 350 },
        { label: '500 × 200 px (Wide)', width: 500, height: 200 },
        { label: '700 × 300 px (Hi-res wide)', width: 700, height: 300 },
      ],
    },
  },
  {
    id: 'ssc',
    name: 'SSC',
    fullName: 'Staff Selection Commission',
    summaryRange: 'Photo & Sign · 10–50 KB',
    disclaimerNote: 'Standard SSC CGL / CHSL / MTS / GD presets. Double-check current portal instructions before uploading.',
    photo: {
      kind: 'photo',
      label: 'Photograph',
      width: 200,
      height: 240,
      minKB: 20,
      maxKB: 50,
      aspectNote: '3.5 cm × 4.5 cm portrait',
      guidelines: [
        'Straight-facing portrait with plain light background',
        'Both ears clearly visible; no spectacles or cap',
        'JPEG format between 20 KB and 50 KB',
      ],
      altSizes: [
        { label: '200 × 240 px (3.5×4.5 cm)', width: 200, height: 240 },
        { label: '276 × 354 px (200 DPI)', width: 276, height: 354 },
      ],
    },
    signature: {
      kind: 'signature',
      label: 'Signature',
      width: 140,
      height: 60,
      minKB: 10,
      maxKB: 20,
      aspectNote: '4.0 cm × 2.0 cm strip',
      guidelines: [
        'Horizontal signature in blue or black ink on white paper',
        'Avoid shadows and blurry camera angles',
        'JPEG format strictly between 10 KB and 20 KB',
      ],
      altSizes: [
        { label: '140 × 60 px (Default)', width: 140, height: 60 },
        { label: '240 × 120 px (4×2 cm)', width: 240, height: 120 },
      ],
    },
  },
];

export const EXAM_MAP: Record<ExamId, ExamConfig> = {
  ibps: EXAM_LIST[0],
  upsc: EXAM_LIST[1],
  ssc: EXAM_LIST[2],
};

export function createDefaultSettings(examId: ExamId, kind: 'photo' | 'signature'): EditSettings {
  const spec = EXAM_MAP[examId][kind];
  const today = new Date();
  const formattedDate = [
    String(today.getDate()).padStart(2, '0'),
    String(today.getMonth() + 1).padStart(2, '0'),
    today.getFullYear(),
  ].join('-');

  return {
    width: spec.width,
    height: spec.height,
    minKB: spec.minKB,
    maxKB: spec.maxKB,
    fitMode: kind === 'signature' ? 'contain' : 'cover',
    format: 'image/jpeg',
    zoom: 1,
    panX: 0,
    panY: 0,
    rotation: 0,
    brightness: 100,
    contrast: kind === 'signature' ? 120 : 100,
    whitenPaper: kind === 'signature',
    threshold: 185,
    addDateStamp: false,
    stampName: '',
    stampDate: formattedDate,
  };
}
