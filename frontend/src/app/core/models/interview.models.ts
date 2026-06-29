export type InterviewType = 'mixed' | 'technical' | 'behavioral';

export interface AnalyzeRequest {
  jd: string;
  role: string;
  level: string;
  interviewType: InterviewType;
  durationMin: number;
}

export interface Topic { name: string; why: string; points: string[]; }
export interface Resource { title: string; url: string; }

export interface StudyPlan {
  summary: string;
  topics: Topic[];
  commonQuestions: string[];
  resources: Resource[];
}

export interface Turn { role: 'ai' | 'user'; text: string; }

export interface NextQuestionRequest {
  jd: string;
  role: string;
  level: string;
  interviewType: InterviewType;
  first: boolean;
  history: Turn[];
}

export interface QaPair { question: string; answer: string; }

export interface ScoreRequest { role: string; level: string; qa: QaPair[]; }

export interface CriterionScore { key: string; score: number; comment: string; }
export interface PerAnswer { index: number; score: number; feedback: string; }

export interface ScoreResponse {
  criteria: CriterionScore[];
  perAnswer: PerAnswer[];
  overallComment: string;
  overall: number;
}

export const CRITERIA_LABELS: Record<string, string> = {
  technical: 'Kiến thức chuyên môn',
  problem: 'Giải quyết vấn đề',
  communication: 'Giao tiếp & trình bày',
  experience: 'Kinh nghiệm & ví dụ',
};

export const CRITERIA_WEIGHTS: Record<string, number> = {
  technical: 0.35,
  problem: 0.25,
  communication: 0.2,
  experience: 0.2,
};
