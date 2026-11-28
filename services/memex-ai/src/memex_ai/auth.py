"""Validate the same user JWT the Java services issue (shared HMAC secret)."""

from typing import Annotated

import jwt
from fastapi import Depends, HTTPException
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer

from memex_ai.settings import settings

_bearer = HTTPBearer(auto_error=False)


def current_user(credentials: Annotated[HTTPAuthorizationCredentials | None, Depends(_bearer)]) -> dict:
    if credentials is None:
        raise HTTPException(status_code=403, detail="missing token")
    try:
        claims = jwt.decode(credentials.credentials, settings.jwt_secret, algorithms=["HS256", "HS384", "HS512"])
    except jwt.PyJWTError:
        raise HTTPException(status_code=403, detail="invalid token") from None
    if claims.get("type") != "access":
        raise HTTPException(status_code=403, detail="wrong token type")
    return claims
