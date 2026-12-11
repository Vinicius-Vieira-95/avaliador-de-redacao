import { provideHttpClient } from '@angular/common/http';
import { HttpTestingController, provideHttpClientTesting } from '@angular/common/http/testing';
import { signal } from '@angular/core';
import { AuthService } from './services/auth.service';
import { TestBed } from '@angular/core/testing';

import { App } from './app';
import { AvaliacaoResponse } from './models/avaliacao.model';

const TEXTO = ('Os algoritmos priorizam conteúdos chocantes. O governo deve criar campanhas. '
  + 'As escolas precisam ensinar a checar a origem das notícias antes de compartilhá-las. '.repeat(4)).trim();

const RESPOSTA: AvaliacaoResponse = {
  notaTotal: 640, anulada: false, motivoAnulacao: '', comentarioGeral: 'Bom começo.',
  proximosPassos: ['Detalhe a proposta'], modelo: 'teste', avaliadoEm: '', aviso: 'Nota estimada.',
  competencias: [1, 2, 3, 4, 5].map(numero => ({
    numero, nome: `Competência ${numero}`, nota: 120 + (numero === 1 ? 40 : 0), justificativa: 'j',
    pontosFortes: [],
    pontosDeMelhoria: numero === 5
      ? [{ trecho: 'O governo deve criar campanhas', trechoEncontrado: true, problema: 'Falta o meio.', sugestao: 'Diga como.' }]
      : [],
  })),
};

function preencherEEnviar(el: HTMLElement, temaValor: string, textoValor: string): void {
  const tema = el.querySelector<HTMLInputElement>('#tema')!;
  const texto = el.querySelector<HTMLTextAreaElement>('#texto')!;
  tema.value = temaValor;
  tema.dispatchEvent(new Event('input'));
  texto.value = textoValor;
  texto.dispatchEvent(new Event('input'));
  el.querySelector<HTMLButtonElement>('button[type=submit]')!.click();
}

describe('App', () => {
  let http: HttpTestingController;
  const sessao = signal<{token:string; expiresIn:number; nome:string}|null>(null);
  function responderConsultas(): void {
    http.match(r => r.url === '/api/historico').forEach(r => r.flush({itens:[], pagina:0, temProxima:false}));
    http.match('/api/creditos').forEach(r => r.flush({plano:'PRO', limite:10, disponiveis:9, renovaEm:'2027-01-01'}));
    http.match('/api/planos').forEach(r => r.flush([]));
  }
  afterEach(() => { responderConsultas(); http.verify(); });

  beforeEach(async () => {
    localStorage.clear();
    sessao.set({token:'teste', expiresIn:1800, nome:'Estudante'});
    await TestBed.configureTestingModule({
      imports: [App],
      providers: [provideHttpClient(), provideHttpClientTesting(), {provide: AuthService, useValue: {sessao, sair: () => sessao.set(null)}}],
    }).compileComponents();
    http = TestBed.inject(HttpTestingController);
  });

  it('não exibe formulário sem autenticação', async () => {
    sessao.set(null);
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    http.expectOne('/api/status').flush({iaConfigurada:true, modelo:'x'});
    await fixture.whenStable();
    expect(fixture.nativeElement.querySelector('#tema')).toBeNull();
    expect(fixture.nativeElement.querySelector('app-autenticacao')).not.toBeNull();
    http.expectNone(r => r.url === '/api/historico');
  });

  it('mostra o status da IA', async () => {
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    http.expectOne('/api/status').flush({ iaConfigurada: true, modelo: 'gpt-teste' });
    responderConsultas();
    await fixture.whenStable();
    await fixture.whenStable();

    expect(fixture.nativeElement.querySelector('.status').textContent).toContain('gpt-teste');
  });

  it('avalia a redação e mostra nota, competências e trecho marcado', async () => {
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    http.expectOne('/api/status').flush({ iaConfigurada: true, modelo: 'gpt-teste' });
    responderConsultas();
    await fixture.whenStable();

    const el: HTMLElement = fixture.nativeElement;
    const tema = el.querySelector<HTMLInputElement>('#tema')!;
    const texto = el.querySelector<HTMLTextAreaElement>('#texto')!;
    tema.value = 'Desinformação';
    tema.dispatchEvent(new Event('input'));
    texto.value = TEXTO;
    texto.dispatchEvent(new Event('input'));
    el.querySelector<HTMLButtonElement>('button[type=submit]')!.click();
    await fixture.whenStable();

    const req = http.expectOne('/api/avaliacoes');
    expect(req.request.body).toEqual({ tema: 'Desinformação', texto: TEXTO });
    req.flush(RESPOSTA);
    await fixture.whenStable();

    expect(el.querySelector('.nota-numero')!.textContent).toContain('640');
    expect(el.querySelectorAll('app-cartao-competencia').length).toBe(5);
    const marca = el.querySelector('mark[data-ref="1"]');
    expect(marca?.textContent).toContain('O governo deve criar campanhas');
  });

  it('mostra o erro devolvido pelo backend', async () => {
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    http.expectOne('/api/status').flush({ iaConfigurada: false, modelo: 'x' });
    responderConsultas();
    await fixture.whenStable();

    const el: HTMLElement = fixture.nativeElement;
    const tema = el.querySelector<HTMLInputElement>('#tema')!;
    const texto = el.querySelector<HTMLTextAreaElement>('#texto')!;
    tema.value = 'Tema';
    tema.dispatchEvent(new Event('input'));
    texto.value = TEXTO;
    texto.dispatchEvent(new Event('input'));
    el.querySelector<HTMLButtonElement>('button[type=submit]')!.click();
    await fixture.whenStable();

    http.expectOne('/api/avaliacoes').flush(
      { mensagem: 'A chave da OpenAI não foi configurada.' },
      { status: 502, statusText: 'Bad Gateway' },
    );
    await fixture.whenStable();

    expect(el.querySelector('[role=alert]')!.textContent).toContain('A chave da OpenAI não foi configurada.');
  });

  it('não envia texto abaixo do tamanho mínimo', async () => {
    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    http.expectOne('/api/status').flush({ iaConfigurada: true, modelo: 'x' });
    responderConsultas();
    await fixture.whenStable();

    const el: HTMLElement = fixture.nativeElement;
    preencherEEnviar(el, 'Tema', 'Texto curto demais.');
    await fixture.whenStable();

    http.expectNone('/api/avaliacoes');
    expect(el.querySelector('.campo-erro')!.textContent).toContain('muito curto');
  });

  it('compara a reescrita na sessão e não restaura dados privados ao recriar', async () => {
    let fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    http.expectOne('/api/status').flush({ iaConfigurada: true, modelo: 'x' });
    responderConsultas();
    await fixture.whenStable();
    let el: HTMLElement = fixture.nativeElement;

    preencherEEnviar(el, 'Desinformação', TEXTO);
    await fixture.whenStable();
    http.expectOne('/api/avaliacoes').flush(RESPOSTA);
    await fixture.whenStable();
    expect(el.querySelector('.comparacao')).toBeNull();

    const reescrita: AvaliacaoResponse = {
      ...RESPOSTA,
      notaTotal: 680,
      competencias: RESPOSTA.competencias.map(c => (c.numero === 5 ? { ...c, nota: c.nota + 40 } : c)),
    };
    preencherEEnviar(el, ' desinformação ', TEXTO);
    await fixture.whenStable();
    http.expectOne('/api/avaliacoes').flush(reescrita);
    await fixture.whenStable();

    expect(el.querySelector('.comparacao')!.textContent).toContain('+40');
    expect(el.querySelectorAll('app-cartao-competencia')[4].querySelector('app-variacao-nota')!.textContent)
      .toContain('+40');

    // Recriar a tela não restaura redações privadas do navegador.
    fixture.destroy();
    fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    http.expectOne('/api/status').flush({ iaConfigurada: true, modelo: 'x' });
    responderConsultas();
    await fixture.whenStable();
    await fixture.whenStable();
    el = fixture.nativeElement;

    expect(el.querySelector('.nota-numero')).toBeNull();
    expect(el.querySelector('.comparacao')).toBeNull();
    http.expectNone('/api/avaliacoes');
  });

  it('remove o rascunho legado por privacidade', async () => {
    localStorage.setItem('corretor-enem:rascunho', JSON.stringify({ tema: 'Tema salvo', texto: 'Texto salvo' }));

    const fixture = TestBed.createComponent(App);
    await fixture.whenStable();
    http.expectOne('/api/status').flush({ iaConfigurada: true, modelo: 'x' });
    responderConsultas();
    await fixture.whenStable();

    const el: HTMLElement = fixture.nativeElement;
    expect(el.querySelector<HTMLInputElement>('#tema')!.value).toBe('');
    expect(el.querySelector<HTMLTextAreaElement>('#texto')!.value).toBe('');
    expect(localStorage.getItem('corretor-enem:rascunho')).toBeNull();
  });
});
