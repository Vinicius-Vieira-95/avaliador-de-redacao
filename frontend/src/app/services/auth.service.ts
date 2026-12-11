import { Injectable, inject, signal } from '@angular/core';
import { HttpClient, HttpInterceptorFn } from '@angular/common/http';
import { tap, catchError, throwError } from 'rxjs';
interface Sessao { token: string; expiresIn: number; nome: string; }
@Injectable({providedIn:'root'})
export class AuthService {
  private readonly http=inject(HttpClient);
  private readonly estado=signal<Sessao|null>(null);
  readonly sessao=this.estado.asReadonly();
  private timer: ReturnType<typeof setTimeout>|undefined;
  entrar(email:string,senha:string,nome?:string) {
    return this.http.post<Sessao>(nome===undefined?'/api/auth/login':'/api/auth/cadastro',
      nome===undefined?{email,senha}:{nome,email,senha}).pipe(tap(s=>{
        this.sair(); this.estado.set(s);
        this.timer=setTimeout(()=>this.sair(),s.expiresIn*1000);
      }));
  }
  sair(){clearTimeout(this.timer);this.estado.set(null);}
}
export const authInterceptor: HttpInterceptorFn=(req,next)=>{
  const auth=inject(AuthService);
  const token=auth.sessao()?.token;
  if(!token || !req.url.startsWith('/api/') || req.url.startsWith('/api/auth/')) return next(req);
  return next(req.clone({setHeaders:{Authorization:'Bearer '+token}})).pipe(
    catchError(e=>{if(e.status===401 && auth.sessao()?.token===token) auth.sair();return throwError(()=>e);}));
};
