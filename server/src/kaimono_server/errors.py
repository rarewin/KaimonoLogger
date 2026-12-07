"""Domain exceptions mapped to HTTP status codes in the API layer."""


class AppError(Exception):
    """Base application error."""


class NotFoundError(AppError):
    """Raised when a requested resource does not exist."""


class ValidationError(AppError):
    """Raised when input data fails domain validation."""


class ConflictError(AppError):
    """Raised when a unique constraint or state conflict occurs."""
