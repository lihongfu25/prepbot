import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import {
  AnalyzeRequest, StudyPlan, NextQuestionRequest, ScoreRequest, ScoreResponse, QaPair, Turn,
  JdCreateRequest, JdView, JdDetail, JdExtract, TopicView, InterviewListItem, DashboardData, SessionReport,
  CvView, MatchResult,
} from '../models/interview.models';

@Injectable({ providedIn: 'root' })
export class InterviewApiService {
  private http = inject(HttpClient);
  private base = environment.apiBaseUrl;

  analyze(req: AnalyzeRequest): Observable<StudyPlan> {
    return this.http.post<StudyPlan>(`${this.base}/analyze`, req);
  }

  nextQuestion(req: NextQuestionRequest): Observable<{ question: string }> {
    return this.http.post<{ question: string }>(`${this.base}/next-question`, req);
  }

  score(req: ScoreRequest): Observable<ScoreResponse> {
    return this.http.post<ScoreResponse>(`${this.base}/score`, req);
  }

  /** Trả về audio blob; nếu backend trả 204 (no TTS) thì blob rỗng -> frontend fallback. */
  tts(text: string, voiceId?: string): Observable<Blob> {
    return this.http.post(`${this.base}/tts`, { text, voiceId }, { responseType: 'blob' });
  }

  /** Gửi audio ghi âm lên backend để chuyển thành text (STT). */
  transcribe(blob: Blob, mime: string): Observable<{ text: string }> {
    const form = new FormData();
    const ext = mime.includes('ogg') ? 'ogg' : mime.includes('mp4') ? 'mp4' : 'webm';
    form.append('audio', blob, `answer.${ext}`);
    return this.http.post<{ text: string }>(`${this.base}/stt`, form);
  }

  /** Một lượt phỏng vấn gộp: gửi audio + ngữ cảnh, nhận {answer, question} trong 1 call. */
  turn(blob: Blob, mime: string, payload: {
    jd: string; role: string; level: string; interviewType: string; history: Turn[]; expectQuestion: boolean;
  }): Observable<{ answer: string; question: string }> {
    const form = new FormData();
    const ext = mime.includes('ogg') ? 'ogg' : mime.includes('mp4') ? 'mp4' : 'webm';
    form.append('audio', blob, `answer.${ext}`);
    form.append('payload', JSON.stringify(payload));
    return this.http.post<{ answer: string; question: string }>(`${this.base}/interview/turn`, form);
  }

  saveSession(payload: {
    role: string; level: string; interviewType: string; qa: QaPair[]; score: ScoreResponse;
    jdId?: string | null; title?: string; company?: string; durationMin?: number;
  }): Observable<unknown> {
    return this.http.post(`${this.base}/sessions`, payload);
  }

  history(): Observable<unknown[]> {
    return this.http.get<unknown[]>(`${this.base}/sessions`);
  }

  /* ---------- JD ---------- */
  createJd(req: JdCreateRequest): Observable<JdView> {
    return this.http.post<JdView>(`${this.base}/jds`, req);
  }
  /** Upload file JD (PDF/ảnh) -> AI tự map role/level/company/body. */
  extractJd(file: File): Observable<JdExtract> {
    const form = new FormData();
    form.append('file', file, file.name);
    return this.http.post<JdExtract>(`${this.base}/jds/extract`, form);
  }
  jds(): Observable<JdView[]> {
    return this.http.get<JdView[]>(`${this.base}/jds`);
  }
  jd(id: string): Observable<JdDetail> {
    return this.http.get<JdDetail>(`${this.base}/jds/${id}`);
  }

  /* ---------- Knowledge ---------- */
  knowledge(jdId: string): Observable<TopicView[]> {
    return this.http.get<TopicView[]>(`${this.base}/jds/${jdId}/knowledge`);
  }

  /* ---------- CV & Match ---------- */
  cv(): Observable<CvView> {
    return this.http.get<CvView>(`${this.base}/cv`);
  }
  uploadCv(file: File): Observable<CvView> {
    const form = new FormData();
    form.append('file', file, file.name);
    return this.http.post<CvView>(`${this.base}/cv`, form);
  }
  match(jdId: string): Observable<MatchResult> {
    return this.http.post<MatchResult>(`${this.base}/jds/${jdId}/match`, {});
  }
  toggleConcept(id: string): Observable<{ ok: boolean }> {
    return this.http.patch<{ ok: boolean }>(`${this.base}/knowledge/concepts/${id}/toggle`, {});
  }

  /* ---------- Interviews / Dashboard ---------- */
  interviews(): Observable<InterviewListItem[]> {
    return this.http.get<InterviewListItem[]>(`${this.base}/interviews`);
  }
  sessionReport(id: string): Observable<SessionReport> {
    return this.http.get<SessionReport>(`${this.base}/sessions/${id}`);
  }
  dashboard(): Observable<DashboardData> {
    return this.http.get<DashboardData>(`${this.base}/dashboard`);
  }
}
