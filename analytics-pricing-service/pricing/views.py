from django.http import JsonResponse, HttpResponseBadRequest
from django.views.decorators.csrf import csrf_exempt
import json
from .models import PremiumRule

@csrf_exempt
def calculate_premium(request):
    if request.method != 'POST':
        return HttpResponseBadRequest('POST required')
    try:
        data = json.loads(request.body)
        product_code = data['product_code']
        coverage_amount = float(data['coverage_amount'])
    except (KeyError, ValueError, json.JSONDecodeError):
        return HttpResponseBadRequest('Invalid payload')

    try:
        rule = PremiumRule.objects.get(product_code=product_code)
    except PremiumRule.DoesNotExist:
        return HttpResponseBadRequest('Unknown product_code')

    base_premium = coverage_amount * float(rule.base_rate)
    tax = base_premium * float(rule.tax_percent) / 100.0
    total = base_premium + tax
    return JsonResponse({
        'product_code': product_code,
        'coverage_amount': coverage_amount,
        'base_premium': round(base_premium, 2),
        'tax': round(tax, 2),
        'total_premium': round(total, 2),
    })

def analytics_summary(request):
    # Placeholder: return static metrics for now
    summary = {
        'total_policies': 0,
        'gross_written_premium': 0.0,
        'claim_loss_ratio': 0.0,
        'average_approval_turnaround_seconds': 0,
    }
    return JsonResponse(summary)

def health_check(request):
    return JsonResponse({'status': 'UP'})
