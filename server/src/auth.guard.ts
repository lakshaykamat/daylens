import { CanActivate, ExecutionContext, Injectable, UnauthorizedException } from '@nestjs/common';
import { createHash, timingSafeEqual } from 'node:crypto';

@Injectable()
export class AuthGuard implements CanActivate {
  private readonly expected: Buffer;

  constructor() {
    const token = process.env.API_TOKEN;
    if (!token || token.length < 32) throw new Error('API_TOKEN must contain at least 32 characters');
    this.expected = createHash('sha256').update(token).digest();
  }

  canActivate(context: ExecutionContext): boolean {
    const request = context.switchToHttp().getRequest();
    const header = request.headers.authorization;
    if (typeof header !== 'string' || !header.startsWith('Bearer ')) throw new UnauthorizedException();
    const actual = createHash('sha256').update(header.slice(7)).digest();
    if (!timingSafeEqual(actual, this.expected)) throw new UnauthorizedException();
    return true;
  }
}
