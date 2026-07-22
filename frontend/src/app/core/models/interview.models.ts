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

/* ===================== JD / Knowledge / Dashboard ===================== */
export interface JdCreateRequest { body: string; title?: string; company?: string; level?: string; }
export interface JdExtract { role: string; level: string; company: string; body: string; }

export interface JdView {
  id: string;        // UUID
  title: string;
  company: string;
  level: string;
  skills: string[];
  date: string;      // dd/MM/yyyy
  status: string;    // ready | interviewed | new
}

export interface JdDetail {
  id: string;        // UUID
  title: string;
  company: string;
  role: string;
  level: string;
  body: string;
  matchFitScore: number | null;
  matchMatched: string[];
  matchMissing: string[];
  matchSuggestion: string;
  matchedAt: string | null;
}

export interface CvView { id: string; fileName: string; summary: string; skills: string[]; createdAt: string; }
export interface MatchResult { fitScore: number; matched: string[]; missing: string[]; suggestion: string; }

export interface ConceptView { id: string; title: string; why: string; core: string; done: boolean; }
export interface TopicView { id: string; name: string; priority: string; items: ConceptView[]; }

export interface InterviewListItem {
  id: string;        // UUID
  jdId: string | null;
  title: string;
  company: string;
  date: string;
  duration: string;
  questions: string;
  score: number | null;   // thang /10
  status: string;         // done | pending
}

export interface SessionReport {
  id: string;        // UUID
  jdId: string | null;
  title: string;
  company: string;
  role: string;
  level: string;
  interviewType: string;
  durationMin: number | null;
  date: string;
  score: ScoreResponse;
  qa: QaPair[];
}

export interface DashboardData {
  jdCount: number;
  interviewCount: number;
  avgScore: string;
  topicsToReview: number;
  recentJds: JdView[];
  recentInterviews: InterviewListItem[];
}
