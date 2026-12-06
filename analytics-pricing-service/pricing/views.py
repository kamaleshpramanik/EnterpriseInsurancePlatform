import json
from datetime import date
from decimal import Decimal, InvalidOperation

from django.core.cache import cache
from django.db import DatabaseError
from django.http import HttpResponseBadRequest, JsonResponse
from django.views.decorators.csrf import csrf_exempt
from django.views.decorators.http import require_GET, require_POST

from . import analytics
from .auth import jwt_required
from .models import PremiumRule
from .rating import RatingError, quote

ANALYTICS_CACHE_SECONDS = 60


@csrf_exempt
@require_POST
def calculate_premium(request):
    """Quote a premium.

    Required: product_code, coverage_amount.
    Optional: date_of_birth (YYYY-MM-DD), effective_date + expiry_date (or term_days), no_claim_years.
    """
    try:
        data = json.loads(request.body)
        product_code = data['product_code']
        coverage = Decimal(str(data['coverage_amount']))
        dob = date.fromisoformat(data['date_of_birth']) if data.get('date_of_birth') else None
        on = date.today()
        term_days = int(data.get('term_days', 365))
        if data.get('effective_date') and data.get('expiry_date'):
            start = date.fromisoformat(data['effective_date'])
            end = date.fromisoformat(data['expiry_date'])
            term_days = (end - start).days + 1
            on = start
        no_claim_years = int(data.get('no_claim_years', 0))
    except (KeyError, ValueError, TypeError, InvalidOperation, json.JSONDecodeError):
        return HttpResponseBadRequest('Invalid payload')

    try:
        result = quote(product_code, coverage, date_of_birth=dob, on=on,
                       term_days=term_days, no_claim_years=no_claim_years)
    except RatingError as e:
        return HttpResponseBadRequest(str(e))
    return JsonResponse(result.as_dict())


@require_GET
def products(request):
    """Products that can be quoted, with their rating parameters."""
    rules = PremiumRule.objects.prefetch_related('age_bands').order_by('product_code')
    return JsonResponse({'products': [{
        'product_code': r.product_code,
        'base_rate': float(r.base_rate),
        'tax_percent': float(r.tax_percent),
        'min_premium': float(r.min_premium),
        'ncd_percent_per_year': float(r.ncd_percent_per_year),
        'max_ncd_percent': float(r.max_ncd_percent),
        'age_bands': [{'min_age': b.min_age, 'max_age': b.max_age, 'multiplier': float(b.multiplier)}
                      for b in r.age_bands.all()],
    } for r in rules]})


def _cached(key, compute):
    data = cache.get(key)
    if data is None:
        try:
            data = compute()
        except DatabaseError:
            return JsonResponse({'detail': 'Policy data is not available yet. Is core-policy-service running?'},
                                status=503)
        cache.set(key, data, ANALYTICS_CACHE_SECONDS)
    return JsonResponse(data, safe=False)


@require_GET
@jwt_required
def analytics_summary(request):
    return _cached('analytics:summary', analytics.summary)


@require_GET
@jwt_required
def analytics_by_product(request):
    return _cached('analytics:by-product', analytics.premium_by_product)


@require_GET
@jwt_required
def analytics_claims_by_month(request):
    return _cached('analytics:claims-by-month', analytics.claims_by_month)


def health_check(request):
    return JsonResponse({'status': 'UP'})
