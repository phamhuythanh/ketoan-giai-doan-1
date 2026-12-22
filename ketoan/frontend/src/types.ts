export interface CompanyItem {
  id: string;
  code: string;
  name: string;
  role: string;
  roleName: string;
}

export interface Me {
  id: string;
  username: string;
  fullName: string;
  systemAdmin: boolean;
  mustChangePassword: boolean;
  totpEnabled: boolean;
  company?: CompanyItem;
  permissions: string[];
  companies: CompanyItem[];
}

export interface Regime {
  code: string;
  name: string;
  legalBasis: string;
  yearStartFrom?: string;
  yearStartTo?: string;
}

export interface FiscalYear {
  id: string;
  name: string;
  startDate: string;
  endDate: string;
  regimeCode: string;
  status: 'OPEN' | 'CLOSED';
}

export interface Member {
  id: string;
  userId: string;
  username: string;
  fullName: string;
  role: string;
  roleName: string;
}

export interface RoleItem {
  code: string;
  name: string;
}

export interface AuditRow {
  id: number;
  at: string;
  username?: string;
  action: string;
  entity?: string;
  entityId?: string;
  detail?: string;
  ip?: string;
}

export interface AuditPage {
  rows: AuditRow[];
  page: number;
  size: number;
  hasMore: boolean;
}

export interface AdminCompany {
  id: string;
  code: string;
  name: string;
  taxCode?: string;
  address?: string;
  active: boolean;
}

export interface AdminUser {
  id: string;
  username: string;
  fullName: string;
  email?: string;
  systemAdmin: boolean;
  active: boolean;
  locked: boolean;
  totpEnabled: boolean;
  mustChangePassword: boolean;
}

export interface TempPassword {
  user: AdminUser;
  temporaryPassword: string;
}
