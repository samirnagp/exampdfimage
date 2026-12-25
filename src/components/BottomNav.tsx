import { CloudUpload, Download, Home } from 'lucide-react';
import type { AppView } from '@/src/types/exam';

interface BottomNavProps {
  activeView: AppView;
  downloadCount: number;
  onNavigate: (view: AppView) => void;
}

export function BottomNav({ activeView, downloadCount, onNavigate }: BottomNavProps) {
  const items: Array<{ id: AppView; label: string; Icon: typeof Home }> = [
    { id: 'home', label: 'Home', Icon: Home },
    { id: 'upload', label: 'Upload', Icon: CloudUpload },
    { id: 'downloads', label: 'Downloads', Icon: Download },
  ];

  return (
    <nav
      aria-label="Primary navigation"
      className="md:hidden fixed bottom-0 left-0 right-0 z-30 bg-light-surface-container-lowest border-t border-light-outline-variant shadow-[0_-4px_16px_rgba(11,28,48,0.06)] px-gutter-lg pt-gutter-sm pb-safe"
    >
      <div className="max-w-md mx-auto grid grid-cols-3 gap-gutter-sm">
        {items.map(({ id, label, Icon }) => {
          const isActive = activeView === id;
          return (
            <button
              key={id}
              type="button"
              onClick={() => onNavigate(id)}
              aria-current={isActive ? 'page' : undefined}
              className={`min-h-[48px] rounded-md flex flex-col items-center justify-center gap-0.5 transition-colors duration-state-change focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-accent-orange focus-visible:ring-offset-1 ${
                isActive
                  ? 'text-accent-orange bg-accent-orange-soft'
                  : 'text-light-on-surface-variant hover:bg-light-surface-container-low'
              }`}
            >
              <div className="relative inline-flex items-center justify-center">
                <Icon
                  className="w-[22px] h-[22px]"
                  strokeWidth={isActive ? 2.4 : 2}
                  aria-hidden="true"
                />
                {id === 'downloads' && downloadCount > 0 && (
                  <span className="absolute -top-1.5 -right-2.5 min-w-[16px] h-[16px] px-1 rounded-full bg-light-primary text-light-on-primary text-[10px] font-mono leading-[16px] text-center tabular-nums">
                    {downloadCount > 9 ? '9+' : downloadCount}
                  </span>
                )}
              </div>
              <span className="font-label text-label-sm">{label}</span>
            </button>
          );
        })}
      </div>
    </nav>
  );
}
