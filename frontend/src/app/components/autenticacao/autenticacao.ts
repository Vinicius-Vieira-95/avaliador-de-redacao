import { Component, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { AuthService } from '../../services/auth.service';
@Component({
 selector:'app-autenticacao',
 imports:[FormsModule],
 template: `
 <section class="auth">
 <h2>{{ cadastro() ? 'Criar conta' : 'Entrar' }}</h2>
 <form #form="ngForm" (ngSubmit)="enviar()">
 @if(cadastro()){<label>Nome <input name="nome" [(ngModel)]="nome" required maxlength="120" autocomplete="name"></label>}
 <label>E-mail <input name="email" type="email" [(ngModel)]="email" required email maxlength="254" autocomplete="email"></label>
 <label>Senha <input name="senha" type="password" [(ngModel)]="senha" required [minlength]="cadastro()?12:1" maxlength="72" [attr.autocomplete]="cadastro()?'new-password':'current-password'"></label>
 <button type="submit" [disabled]="ocupado() || form.invalid">{{ cadastro()?'Cadastrar':'Entrar' }}</button>
 </form>
 @if(erro()){<p role="alert">{{erro()}}</p>}
 <button type="button" [disabled]="ocupado()" (click)="alternar()">{{cadastro()?'Já tenho conta':'Criar conta'}}</button>
 </section>`,
 styles:[`.auth{max-width:420px;margin:2rem auto;padding:1.5rem}label{display:grid;gap:.4rem;margin:1rem 0}input,button{padding:.7rem;font:inherit}button{margin:.5rem 0}`]
})
export class Autenticacao {
 private auth=inject(AuthService);
 cadastro=signal(false); ocupado=signal(false); erro=signal('');
 nome='';email='';senha='';
 alternar(){this.cadastro.update(v=>!v);this.senha='';this.erro.set('');}
 enviar(){
  if(this.ocupado())return;
  this.ocupado.set(true);this.erro.set('');
  this.auth.entrar(this.email,this.senha,this.cadastro()?this.nome:undefined).subscribe({
   next:()=>{this.senha='';this.ocupado.set(false);},
   error:e=>{this.senha='';this.ocupado.set(false);this.erro.set(e.error?.mensagem??'Não foi possível autenticar.');}
  });
 }
}
