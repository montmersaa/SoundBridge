import { create } from 'zustand';

export type Step = 'connect' | 'select' | 'progress' | 'report';

interface TransferFlowState {
  step: Step;
  jobId: string | null;
  goTo: (step: Step, jobId?: string) => void;
  reset: () => void;
}

/** Which screen is showing, and the transfer it is about. No router is installed, so this is the router. */
export const useTransferStore = create<TransferFlowState>()((set) => ({
  step: 'connect',
  jobId: null,
  goTo: (step, jobId) => set((s) => ({ step, jobId: jobId ?? s.jobId })),
  reset: () => set({ step: 'select', jobId: null }),
}));
