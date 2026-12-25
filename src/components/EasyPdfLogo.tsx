interface EasyPdfLogoProps {
  onClick?: () => void;
}

export function EasyPdfLogo({ onClick }: EasyPdfLogoProps) {
  const content = (
    <div className="flex items-center gap-gutter-sm shrink-0">
      <svg className="w-8 h-8 shrink-0" viewBox="0 0 36 36" fill="none" aria-hidden="true">
        <path
          d="M5 4C5 2.89543 5.89543 2 7 2H17L22 7V21C22 22.1046 21.1046 23 20 23H7C5.89543 23 5 22.1046 5 21V4Z"
          fill="#E12D48"
        />
        <path d="M17 2L22 7H18C17.4477 7 17 6.55228 17 6V2Z" fill="#FFB3B4" />
        <rect
          x="13"
          y="12"
          width="18"
          height="18"
          rx="3"
          fill="#FFFFFF"
          stroke="#1A56DB"
          strokeWidth="2.2"
        />
        <path d="M16 26L20.5 21L23.5 24L26 22L28 26H16Z" fill="#0D9488" />
        <circle cx="24.5" cy="17.5" r="1.8" fill="#1A56DB" />
        <path
          d="M27 4L24 7M24 7H27.5M24 7V3.5"
          stroke="#1A56DB"
          strokeWidth="2"
          strokeLinecap="round"
          strokeLinejoin="round"
        />
        <path
          d="M7 29L10 26M10 26H6.5M10 26V29.5"
          stroke="#1A56DB"
          strokeWidth="2"
          strokeLinecap="round"
          strokeLinejoin="round"
        />
      </svg>
      <div className="flex flex-col text-left">
        <div className="flex items-baseline leading-none">
          <span className="font-headline text-title-lg text-brand-navy tracking-tight">Easy</span>
          <span className="font-headline text-title-lg text-light-secondary tracking-tight">PDF</span>
        </div>
        <span className="font-label text-label-sm text-light-on-surface-variant leading-tight">
          easypdf.website
        </span>
      </div>
    </div>
  );

  if (onClick) {
    return (
      <button
        type="button"
        onClick={onClick}
        className="rounded-md focus-visible:outline-none focus-visible:ring-2 focus-visible:ring-accent-orange focus-visible:ring-offset-2"
        aria-label="Go to EasyPDF Exam Home"
      >
        {content}
      </button>
    );
  }

  return content;
}
