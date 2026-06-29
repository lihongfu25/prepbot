import { Injectable, inject } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { environment } from '../../../environments/environment';
import {
  AnalyzeRequest, StudyPlan, NextQuestionRequest, ScoreRequest, ScoreResponse, QaPair,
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

  saveSession(payload: {
    role: string; level: string; interviewType: string; qa: QaPair[]; score: ScoreResponse;
  }): Observable<unknown> {
    return this.http.post(`${this.base}/sessions`, payload);
  }

  history(): Observable<unknown[]> {
    return this.http.get<unknown[]>(`${this.base}/sessions`);
  }
}
