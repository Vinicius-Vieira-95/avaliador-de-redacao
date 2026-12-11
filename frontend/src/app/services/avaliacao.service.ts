import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { catchError, Observable, throwError } from 'rxjs';

import { AvaliacaoRequest, AvaliacaoResponse, StatusIA } from '../models/avaliacao.model';

export interface HistoricoResumo { id: number; tema: string; notaTotal: number; avaliadoEm: string; }
export interface HistoricoPagina { itens: HistoricoResumo[]; pagina: number; temProxima: boolean; }
export interface HistoricoDetalhe { id: number; tema: string; texto: string; avaliacao: AvaliacaoResponse; }

export interface SaldoCredito { plano:string; limite:number; disponiveis:number; renovaEm:string; }
export interface PlanoCredito { codigo:string; creditos:number; precoCentavos:number; }
@Injectable({ providedIn: 'root' })
export class AvaliacaoService {
  private readonly http = inject(HttpClient);
  private readonly baseUrl = '/api';

  avaliar(request: AvaliacaoRequest): Observable<AvaliacaoResponse> {
    return this.http
      .post<AvaliacaoResponse>(`${this.baseUrl}/avaliacoes`, request)
      .pipe(catchError(erro => throwError(() => new Error(mensagemDeErro(erro)))));
  }

  historico(pagina=0): Observable<HistoricoPagina> {
    return this.http.get<HistoricoPagina>(`${this.baseUrl}/historico`, {params:{pagina}});
  }
  detalhe(id:number): Observable<HistoricoDetalhe> {
    return this.http.get<HistoricoDetalhe>(`${this.baseUrl}/historico/${id}`);
  }

  checkout():Observable<{url:string}>{return this.http.post<{url:string}>(`${this.baseUrl}/pagamentos/checkout`,{});}
  creditos():Observable<SaldoCredito>{return this.http.get<SaldoCredito>(`${this.baseUrl}/creditos`);}
  planos():Observable<PlanoCredito[]>{return this.http.get<PlanoCredito[]>(`${this.baseUrl}/planos`);}
  status(): Observable<StatusIA> {
    return this.http.get<StatusIA>(`${this.baseUrl}/status`);
  }
}

export function mensagemDeErro(erro: HttpErrorResponse): string {
  if (erro.status === 402) return 'Você não possui créditos disponíveis neste mês.';
  if (erro.status === 0) {
    return 'Não foi possível conectar ao servidor. Verifique sua internet e tente de novo em instantes.';
  }
  const mensagem = erro.error?.mensagem;
  return typeof mensagem === 'string' && mensagem
    ? mensagem
    : `Erro inesperado ao avaliar a redação (HTTP ${erro.status}).`;
}
