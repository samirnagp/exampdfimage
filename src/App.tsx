import { useCallback, useEffect, useState } from 'react';
import { AppHeader } from '@/src/components/AppHeader';
import { BottomNav } from '@/src/components/BottomNav';
import { DownloadPage } from '@/src/components/DownloadPage';
import { ExamHome } from '@/src/components/ExamHome';
import { ExamUpload } from '@/src/components/ExamUpload';
import { EXAM_MAP } from '@/src/data/exams';
import {
  clearAllDownloads,
  deleteDownload,
  getAllDownloads,
  saveDownload,
} from '@/src/lib/storage';
import type {
  AppView,
  AssetKind,
  ExamId,
  ProcessedAsset,
  SavedDownload,
} from '@/src/types/exam';

function parseHashRoute(): { view: AppView; exam: ExamId } {
  const hash = window.location.hash.replace(/^#/, '').toLowerCase();
  if (hash === 'ibps' || hash === 'upsc' || hash === 'ssc') {
    return { view: 'upload', exam: hash };
  }
  if (hash === 'upload') {
    return { view: 'upload', exam: 'ibps' };
  }
  if (hash === 'downloads') {
    return { view: 'downloads', exam: 'ibps' };
  }
  return { view: 'home', exam: 'ibps' };
}

export default function App() {
  const initial = parseHashRoute();
  const [activeView, setActiveView] = useState<AppView>(initial.view);
  const [selectedExam, setSelectedExam] = useState<ExamId>(initial.exam);
  const [downloads, setDownloads] = useState<SavedDownload[]>([]);
  const [isLoadingDownloads, setIsLoadingDownloads] = useState(true);

  useEffect(() => {
    let mounted = true;
    getAllDownloads()
      .then((list) => {
        if (mounted) {
          setDownloads(list);
          setIsLoadingDownloads(false);
        }
      })
      .catch(() => {
        if (mounted) setIsLoadingDownloads(false);
      });
    return () => {
      mounted = false;
    };
  }, []);

  useEffect(() => {
    const onHashChange = () => {
      const next = parseHashRoute();
      setActiveView(next.view);
      if (next.view === 'upload') {
        setSelectedExam(next.exam);
      }
    };
    window.addEventListener('hashchange', onHashChange);
    return () => window.removeEventListener('hashchange', onHashChange);
  }, []);

  useEffect(() => {
    const titles: Record<AppView, string> = {
      home: 'EasyPDF — Exam Home',
      upload: `EasyPDF — ${EXAM_MAP[selectedExam].name} Upload & Resize`,
      downloads: 'EasyPDF — Downloads',
    };
    document.title = titles[activeView];
  }, [activeView, selectedExam]);

  const navigateTo = useCallback(
    (view: AppView, examOverride?: ExamId) => {
      const targetExam = examOverride ?? selectedExam;
      setActiveView(view);
      if (examOverride) setSelectedExam(examOverride);

      const nextHash =
        view === 'home' ? '' : view === 'downloads' ? '#downloads' : `#${targetExam}`;
      if (window.location.hash !== nextHash) {
        window.history.pushState(null, '', nextHash || window.location.pathname);
      }
      window.scrollTo({ top: 0, behavior: 'smooth' });
    },
    [selectedExam]
  );

  const handleSelectExam = useCallback(
    (examId: ExamId) => {
      navigateTo('upload', examId);
    },
    [navigateTo]
  );

  const handleSaveAsset = useCallback(
    async (examId: ExamId, kind: AssetKind, asset: ProcessedAsset) => {
      const entry: SavedDownload = {
        id: `${examId}_${kind}_${asset.filename}_${Date.now()}`,
        examId,
        examName: EXAM_MAP[examId].name,
        kind,
        filename: asset.filename,
        width: asset.width,
        height: asset.height,
        sizeBytes: asset.sizeBytes,
        sizeKB: asset.sizeKB,
        format: asset.format,
        createdAt: Date.now(),
        dataUrl: asset.dataUrl,
      };
      await saveDownload(entry);
      setDownloads((prev) => [entry, ...prev.slice(0, 49)]);
    },
    []
  );

  const handleDeleteDownload = useCallback(async (id: string) => {
    await deleteDownload(id);
    setDownloads((prev) => prev.filter((item) => item.id !== id));
  }, []);

  const handleClearAllDownloads = useCallback(async () => {
    await clearAllDownloads();
    setDownloads([]);
  }, []);

  return (
    <div className="min-h-screen w-full bg-light-surface text-light-on-surface flex flex-col justify-between">
      <AppHeader
        activeView={activeView}
        downloadCount={downloads.length}
        onNavigate={(view) => navigateTo(view)}
      />

      {activeView === 'home' && <ExamHome onSelectExam={handleSelectExam} />}

      {activeView === 'upload' && (
        <ExamUpload
          selectedExam={selectedExam}
          onChangeExam={(examId) => {
            setSelectedExam(examId);
            window.history.replaceState(null, '', `#${examId}`);
          }}
          onBackHome={() => navigateTo('home')}
          onSaveAsset={handleSaveAsset}
        />
      )}

      {activeView === 'downloads' && (
        <DownloadPage
          downloads={downloads}
          isLoading={isLoadingDownloads}
          onDelete={handleDeleteDownload}
          onClearAll={handleClearAllDownloads}
          onGoToUpload={() => navigateTo('upload', selectedExam)}
        />
      )}

      <BottomNav
        activeView={activeView}
        downloadCount={downloads.length}
        onNavigate={(view) => navigateTo(view)}
      />
    </div>
  );
}
