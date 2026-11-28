from django.http import JsonResponse
from django.urls import path
from . import views

urlpatterns = [
    path('premium/calculate/', views.calculate_premium, name='calculate_premium'),
    path('analytics/summary/', views.analytics_summary, name='analytics_summary'),
    path('health/', views.health_check, name='health'),
]
