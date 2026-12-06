import type { ReactNode } from 'react';
import Navbar from './Navbar';
import { Footer } from './Footer';
import { useSidebarState } from '../hooks/useSidebarState';

interface LayoutProps {
    children: ReactNode;
    fullBleedHero?: boolean;
}

export const Layout = ({ children, fullBleedHero = false }: LayoutProps) => {
    const { collapsed } = useSidebarState();

    return (
        <div className="min-h-screen bg-[var(--bg-primary)] text-[var(--text-primary)] flex flex-col transition-colors duration-250">
            <Navbar />

            <div
                className={`flex-1 flex flex-col transition-[padding] duration-300 ease-out ${
                    collapsed ? 'xl:pl-[76px]' : 'xl:pl-[240px]'
                }`}
            >
                <main
                    className={`flex-1 main-shell-pad min-h-[calc(100vh-4rem)] ${
                        fullBleedHero ? 'pt-0' : 'pt-14 sm:pt-16'
                    }`}
                >
                    {children}
                </main>

                <div className="pb-20 md:pb-0">
                    <Footer />
                </div>
            </div>
        </div>
    );
};
