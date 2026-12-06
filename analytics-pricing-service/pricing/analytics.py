"""Business metrics computed from core-policy-service's tables (schema CORE_DB_SCHEMA)."""
from decimal import Decimal

from django.conf import settings
from django.db import connection


def _schema() -> str:
    schema = settings.CORE_DB_SCHEMA
    if not schema.isidentifier():
        raise ValueError('Invalid CORE_DB_SCHEMA')
    return schema


def _rows(sql: str, params=()):
    with connection.cursor() as cur:
        cur.execute(sql.replace('{s}', _schema()), params)
        cols = [c[0] for c in cur.description]
        return [dict(zip(cols, row)) for row in cur.fetchall()]


def _num(value) -> float:
    return float(value or 0)


def _ratio(numerator, denominator) -> float:
    return round(float(numerator) / float(denominator), 4) if denominator else 0.0


def summary() -> dict:
    policies = {r['status']: r['n'] for r in _rows(
        'select status, count(*) as n from {s}.policies group by status')}
    claims = {r['status']: r['n'] for r in _rows(
        'select status, count(*) as n from {s}.claims group by status')}
    kyc = {r['kyc_status']: r['n'] for r in _rows(
        'select kyc_status, count(*) as n from {s}.customers group by kyc_status')}
    money = _rows("""
        select
          (select coalesce(sum(premium), 0) from {s}.policies
            where status in ('ACTIVE', 'EXPIRED')) as gwp,
          (select coalesce(sum(loss_amount), 0) from {s}.claims) as claimed,
          (select coalesce(sum(c.loss_amount), 0) from {s}.claims c
            where exists (select 1 from {s}.claim_events e
                          where e.claim_id = c.id and e.event_type = 'APPROVED')) as paid
    """)[0]
    turnaround = _rows("""
        select avg(extract(epoch from d.event_ts - f.event_ts)) / 3600 as hours
        from {s}.claim_events f
        join {s}.claim_events d on d.claim_id = f.claim_id and d.event_type in ('APPROVED', 'REJECTED')
        where f.event_type = 'FILED'
    """)[0]['hours']
    gwp = Decimal(money['gwp'])
    return {
        'customers': {'total': sum(kyc.values()), 'by_kyc_status': kyc},
        'policies': {'total': sum(policies.values()), 'active': policies.get('ACTIVE', 0),
                     'by_status': policies},
        'claims': {'total': sum(claims.values()), 'open': claims.get('FILED', 0) + claims.get('UNDER_REVIEW', 0),
                   'by_status': claims},
        'gross_written_premium': _num(gwp),
        'total_claimed': _num(money['claimed']),
        'paid_losses': _num(money['paid']),
        'loss_ratio': _ratio(money['paid'], gwp),
        'average_decision_hours': round(_num(turnaround), 2),
    }


def premium_by_product() -> list:
    rows = _rows("""
        select p.product_code,
               count(*) filter (where p.status = 'ACTIVE') as active_policies,
               coalesce(sum(p.premium) filter (where p.status in ('ACTIVE', 'EXPIRED')), 0) as gwp,
               coalesce(sum(c.paid), 0) as paid_losses,
               coalesce(sum(c.claims), 0) as claims
        from {s}.policies p
        left join (
            select cl.policy_id, count(*) as claims,
                   sum(cl.loss_amount) filter (where exists (
                       select 1 from {s}.claim_events e
                       where e.claim_id = cl.id and e.event_type = 'APPROVED')) as paid
            from {s}.claims cl group by cl.policy_id
        ) c on c.policy_id = p.id
        group by p.product_code
        order by gwp desc
    """)
    return [{
        'product_code': r['product_code'],
        'active_policies': r['active_policies'],
        'gross_written_premium': _num(r['gwp']),
        'claims': int(r['claims']),
        'paid_losses': _num(r['paid_losses']),
        'loss_ratio': _ratio(r['paid_losses'], r['gwp']),
    } for r in rows]


def claims_by_month(months: int = 12) -> list:
    rows = _rows("""
        select to_char(date_trunc('month', m), 'YYYY-MM') as month,
               count(c.id) as claims,
               coalesce(sum(c.loss_amount), 0) as claimed
        from generate_series(date_trunc('month', current_date) - (%s - 1) * interval '1 month',
                             date_trunc('month', current_date), interval '1 month') as m
        left join {s}.claims c on date_trunc('month', c.created_at) = m
        group by m order by m
    """, (months,))
    return [{'month': r['month'], 'claims': r['claims'], 'claimed': _num(r['claimed'])} for r in rows]
