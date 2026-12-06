"""Checks the JWT issued by core-policy-service, so one login works for both services."""
import hashlib
from functools import wraps

import jwt
from django.conf import settings
from django.http import JsonResponse


def _key() -> bytes:
    # Same derivation as JwtService in core-policy-service: SHA-256 of the shared secret.
    return hashlib.sha256(settings.JWT_SECRET.encode('utf-8')).digest()


def jwt_required(view):
    @wraps(view)
    def wrapper(request, *args, **kwargs):
        header = request.headers.get('Authorization', '')
        if not header.startswith('Bearer '):
            return JsonResponse({'detail': 'Login required'}, status=401)
        try:
            claims = jwt.decode(header[7:], _key(), algorithms=['HS256'])
        except jwt.PyJWTError:
            return JsonResponse({'detail': 'Invalid or expired token'}, status=401)
        request.jwt_claims = claims
        return view(request, *args, **kwargs)
    return wrapper
