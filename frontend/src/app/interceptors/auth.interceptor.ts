import { HttpInterceptorFn } from '@angular/common/http';

export const authInterceptor: HttpInterceptorFn = (req, next) => {
  const token = localStorage.getItem('token');
  const apiUrl = new URL('http://localhost:8080/api');
  const requestUrl = new URL(req.url, window.location.origin);
  const isApiRequest = requestUrl.origin === apiUrl.origin &&
    (requestUrl.pathname === apiUrl.pathname || requestUrl.pathname.startsWith(`${apiUrl.pathname}/`));

  if (token && isApiRequest) {
    req = req.clone({ setHeaders: { Authorization: `Bearer ${token}` } });
  }
  return next(req);
};
