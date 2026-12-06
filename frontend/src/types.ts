export type Role = 'ADMIN' | 'UNDERWRITER' | 'CLAIMS_ADJUSTER' | 'AGENT';
export type KycStatus = 'PENDING' | 'VERIFIED' | 'REJECTED';
export type PolicyStatus = 'PENDING' | 'ACTIVE' | 'CANCELLED' | 'EXPIRED';
export type ClaimStatus = 'FILED' | 'UNDER_REVIEW' | 'APPROVED' | 'REJECTED' | 'CLOSED';

export interface User { id: number; username: string; fullName: string; role: Role; }

export interface Page<T> { items: T[]; page: number; size: number; totalItems: number; totalPages: number; }

export interface Customer {
  id: number; email: string; firstName: string; lastName: string; dateOfBirth: string;
  address: string | null; phone: string | null; kycStatus: KycStatus; createdAt: string;
}

export interface Policy {
  id: number; policyNumber: string; customerId: number; customerName: string; productCode: string;
  effectiveDate: string; expiryDate: string; coverageAmount: number; premium: number | null;
  status: PolicyStatus; renewedFromId: number | null; createdAt: string;
}

export interface Claim {
  id: number; claimNumber: string; policyId: number; policyNumber: string; status: ClaimStatus;
  incidentDate: string; lossAmount: number; description: string | null; adjusterId: number | null;
  adjusterName: string | null; createdAt: string;
}

export interface ClaimEvent {
  id: number; eventType: string; performedById: number; performedBy: string; notes: string | null; timestamp: string;
}

export interface Quote {
  product_code: string; coverage_amount: number; base_premium: number; age: number | null; age_factor: number;
  term_days: number; term_factor: number; no_claim_discount_percent: number; no_claim_discount: number;
  net_premium: number; tax_percent: number; tax: number; total_premium: number;
}

export interface Summary {
  customers: { total: number; by_kyc_status: Record<string, number> };
  policies: { total: number; active: number; by_status: Record<string, number> };
  claims: { total: number; open: number; by_status: Record<string, number> };
  gross_written_premium: number; total_claimed: number; paid_losses: number; loss_ratio: number;
  average_decision_hours: number;
}

export interface ProductRow {
  product_code: string; active_policies: number; gross_written_premium: number; claims: number;
  paid_losses: number; loss_ratio: number;
}

export interface MonthRow { month: string; claims: number; claimed: number; }
