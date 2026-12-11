import { Component, computed, inject, OnInit, signal, effect } from '@angular/core';

import { FormularioRedacao } from './components/formulario-redacao/formulario-redacao';
import { ResultadoAvaliacao } from './components/resultado-avaliacao/resultado-avaliacao';
import { AvaliacaoRequest, StatusIA } from './models/avaliacao.model';
import { AvaliacaoService, HistoricoPagina, SaldoCredito, PlanoCredito } from './services/avaliacao.service';
import { AvaliacaoSalva, mesmoTema } from './utils/armazenamento';

import { AuthService } from './services/auth.service';
import { Autenticacao } from './components/autenticacao/autenticacao';

type EstadoStatus = 'verificando' | 'pronto' | 'sem-chave' | 'offline';

@Component({
  selector: 'app-root',
  imports: [FormularioRedacao, ResultadoAvaliacao, Autenticacao],
  templateUrl: './app.html',
  styleUrl: './app.css',
})
export class App implements OnInit {
  protected readonly auth = inject(AuthService);
  private readonly avaliacaoService = inject(AvaliacaoService);

  protected readonly estadoStatus = signal<EstadoStatus>('verificando');
  protected readonly status = signal<StatusIA | null>(null);
  protected readonly carregando = signal(false);
  protected readonly erro = signal('');

  /** Avaliação exibida, restaurada do navegador se a página for recarregada. */
  private readonly salva = signal<AvaliacaoSalva | null>(null);
  protected readonly avaliacao = computed(() => this.salva()?.avaliacao ?? null);
  protected readonly anterior = computed(() => this.salva()?.anterior ?? null);
  protected readonly textoAvaliado = computed(() => this.salva()?.texto ?? '');

  protected readonly historico = signal<HistoricoPagina|null>(null);
  protected readonly erroHistorico = signal('');
  protected readonly carregandoHistorico = signal(false);
  private consulta = 0;

  protected listarHistorico(pagina=0): void {
    const sessao=this.auth.sessao();
    if(!sessao)return;
    const consulta=++this.consulta;
    this.carregandoHistorico.set(true);
    this.erroHistorico.set('');
    this.avaliacaoService.historico(pagina).subscribe({
      next: dados=>{if(this.auth.sessao()===sessao && consulta===this.consulta){this.historico.set(dados);this.carregandoHistorico.set(false);}},
      error:()=>{if(this.auth.sessao()===sessao && consulta===this.consulta){this.erroHistorico.set('Não foi possível carregar o histórico.');this.carregandoHistorico.set(false);}}
    });
  }

  protected abrirRedacao(id:number):void {
    const sessao=this.auth.sessao();
    if(!sessao || this.carregando())return;
    this.carregando.set(true);
    this.erroHistorico.set('');
    this.avaliacaoService.detalhe(id).subscribe({
      next:r=>{if(this.auth.sessao()===sessao){this.salva.set({tema:r.tema,texto:r.texto,avaliacao:r.avaliacao,anterior:null});this.carregando.set(false);}},
      error:()=>{if(this.auth.sessao()===sessao){this.erroHistorico.set('Não foi possível abrir a redação.');this.carregando.set(false);}}
    });
  }

  protected readonly saldo = signal<SaldoCredito|null>(null);
  protected readonly planos = signal<PlanoCredito[]>([]);
  protected readonly erroSaldo = signal('');
  protected contratando = signal(false);
  protected contratar():void {
    if(this.contratando())return;
    const sessao=this.auth.sessao();this.contratando.set(true);
    this.avaliacaoService.checkout().subscribe({next:r=>{this.contratando.set(false);if(this.auth.sessao()===sessao)window.location.assign(r.url);},error:()=>{this.contratando.set(false);this.erroSaldo.set("Checkout indisponível. Tente novamente mais tarde.");}});
  }
  protected atualizarSaldo():void {
    const sessao=this.auth.sessao();
    if(!sessao)return;
    this.erroSaldo.set('');
    this.avaliacaoService.creditos().subscribe({
      next:s=>{if(this.auth.sessao()===sessao)this.saldo.set(s);},
      error:()=>{if(this.auth.sessao()===sessao)this.erroSaldo.set('Não foi possível consultar os créditos.');}
    });
    this.avaliacaoService.planos().subscribe({
      next:p=>{if(this.auth.sessao()===sessao)this.planos.set(p);},
      error:()=>{if(this.auth.sessao()===sessao)this.erroSaldo.set('Não foi possível consultar os planos.');}
    });
  }
  constructor() {
    effect(() => { const sessao=this.auth.sessao(); this.salva.set(null); this.historico.set(null); this.erroHistorico.set(''); this.erro.set(''); this.carregando.set(false); this.carregandoHistorico.set(false); this.saldo.set(null); this.planos.set([]); this.erroSaldo.set(''); if(sessao){this.listarHistorico();this.atualizarSaldo();} });
  }

  ngOnInit(): void {
    this.avaliacaoService.status().subscribe({
      next: status => {
        this.status.set(status);
        this.estadoStatus.set(status.iaConfigurada ? 'pronto' : 'sem-chave');
      },
      error: () => this.estadoStatus.set('offline'),
    });
  }

  protected avaliar(request: AvaliacaoRequest): void {
    const sessao = this.auth.sessao();
    if (!sessao) return;
    this.carregando.set(true);
    this.erro.set('');

    this.avaliacaoService.avaliar(request).subscribe({
      next: resposta => {
        if (this.auth.sessao() !== sessao) return;
        // Reescrita do mesmo tema: a avaliação atual passa a ser a referência para comparar.
        const atual = this.salva();
        const anterior = atual && mesmoTema(atual.tema, request.tema) ? atual.avaliacao : null;
        const nova: AvaliacaoSalva = { tema: request.tema, texto: request.texto, avaliacao: resposta, anterior };
        this.salva.set(nova);
        this.listarHistorico();
        this.atualizarSaldo();

        this.carregando.set(false);
        if (window.innerWidth <= 900) {
          setTimeout(() => document.getElementById('resultado')?.scrollIntoView({ behavior: 'smooth' }));
        }
      },
      error: (e: Error) => {
        if (this.auth.sessao() !== sessao) return;
        this.erro.set(e.message);
        this.atualizarSaldo();
        this.carregando.set(false);
      },
    });
  }
}
