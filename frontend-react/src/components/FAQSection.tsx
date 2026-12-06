import { useState } from 'react';
import { ChevronDown, HelpCircle } from 'lucide-react';
import { useLang } from '../context/LanguageContext';

const FAQ_KEYS = [
    'faqFree', 'faqUpdate', 'faqQuality', 'faqDevice', 'faqServer',
    'faqSeek', 'faqTheater', 'faqDub', 'faqAnime', 'faqSpeed',
] as const;

export const FAQSection = () => {
    const { t } = useLang();
    const [open, setOpen] = useState<number>(0);

    return (
        <section id="faq" className="px-4 sm:px-6 lg:px-10 my-10 max-w-4xl mx-auto scroll-mt-24">
            <div className="mb-6 text-center space-y-1.5">
                <div className="inline-flex items-center justify-center w-9 h-9 rounded-full bg-[var(--accent-bg)] text-[var(--accent)] mb-1">
                    <HelpCircle size={18} />
                </div>
                <h2 className="text-xl sm:text-2xl font-bold text-[var(--text-primary)] tracking-tight">
                    {t.faqTitle}
                </h2>
                <p className="text-sm text-[var(--text-muted)]">{t.faqSubtitle}</p>
            </div>

            <div className="rounded-2xl bg-[var(--bg-secondary)] border border-[var(--border-subtle)] divide-y divide-[var(--separator)] overflow-hidden">
                {FAQ_KEYS.map((key, i) => {
                    const isOpen = open === i;
                    return (
                        <div key={key} className={`faq-item ${isOpen ? 'active' : ''}`}>
                            <button
                                type="button"
                                aria-expanded={isOpen}
                                onClick={() => setOpen(isOpen ? -1 : i)}
                                className="w-full min-h-[52px] flex items-center justify-between gap-4 px-4 sm:px-5 py-3.5 text-left hover:bg-[var(--bg-tertiary)]/50 transition-colors"
                            >
                                <span className={`text-sm font-semibold leading-snug ${isOpen ? 'text-[var(--accent)]' : 'text-[var(--text-primary)]'}`}>
                                    {t[`${key}Q` as keyof typeof t] as string}
                                </span>
                                <ChevronDown
                                    size={16}
                                    className={`shrink-0 transition-transform duration-200 ${isOpen ? 'rotate-180 text-[var(--accent)]' : 'text-[var(--text-muted)]'}`}
                                />
                            </button>
                            <div className="faq-answer-wrapper">
                                <div className="faq-answer-inner">
                                    <div className="px-4 sm:px-5 pb-4 pt-1 text-sm text-[var(--text-secondary)] leading-relaxed">
                                        {t[`${key}A` as keyof typeof t] as string}
                                    </div>
                                </div>
                            </div>
                        </div>
                    );
                })}
            </div>
        </section>
    );
};
