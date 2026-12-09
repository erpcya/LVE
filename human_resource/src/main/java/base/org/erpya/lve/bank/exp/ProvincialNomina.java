/*************************************************************************************
 * Product: Adempiere ERP & CRM Smart Business Solution                              *
 * Copyright (C) 2012-2018 E.R.P. Consultores y Asociados, C.A.                      *
 * Contributor(s): Yamel Senih ysenih@erpya.com                                      *
 * This program is free software: you can redistribute it and/or modify              *
 * it under the terms of the GNU General Public License as published by              *
 * the Free Software Foundation, either version 3 of the License, or                 *
 * (at your option) any later version.                                               *
 * This program is distributed in the hope that it will be useful,                   *
 * but WITHOUT ANY WARRANTY; without even the implied warranty of                    *
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the                     *
 * GNU General Public License for more details.                                      *
 * You should have received a copy of the GNU General Public License                 *
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.            *
 ************************************************************************************/
package org.erpya.lve.bank.exp;

import java.io.File;
import java.util.List;
import java.util.Optional;

import org.compiere.model.MBPBankAccount;
import org.compiere.model.MBPartner;
import org.compiere.model.MPaySelectionCheck;
import org.compiere.util.CLogger;
import org.compiere.util.Env;
import org.compiere.util.Msg;
import org.compiere.util.Util;

/**
 * Provincial payroll payment export.
 */
public class ProvincialNomina extends LVEPaymentExportList {

	private static final CLogger LOG = CLogger.getCLogger(ProvincialNomina.class);
	private static final String SEPARATOR = " ";

	@Override
	public int exportToFileAsPayroll(List<MPaySelectionCheck> checks, File file, StringBuffer error) {
		if (checks == null || checks.isEmpty()) {
			return 0;
		}

		try {
			openFileWriter(file, checks);
			checks.stream()
					.filter(check -> check != null)
					.forEach(check -> writePayrollLine(check));
			closeFileWriter();
		} catch (Exception exception) {
			addError(exception.toString());
		} finally {
			closeFileWriter();
			error.append(getError());
			if (error.length() > 0) {
				setExportedPayments(-1);
			}
		}
		return getExportedPayments();
	}

	private void writePayrollLine(MPaySelectionCheck check) {
		MBPartner businessPartner = MBPartner.get(check.getCtx(), check.getC_BPartner_ID());
		MBPBankAccount bankAccount = getBPAccountInfo(check, true);
		if (bankAccount == null) {
			addError(Msg.parseTranslation(Env.getCtx(),
					"@C_BP_BankAccount_ID@ @NotFound@: "
							+ businessPartner.getValue() + " - " + businessPartner.getName()));
			return;
		}

		String accountNo = processValue(bankAccount.getAccountNo());
		if (Optional.ofNullable(accountNo).isPresent()) {
			accountNo = leftPadding(accountNo, 20, "0", true);
		} else {
			addError(Msg.parseTranslation(Env.getCtx(),
					"@AccountNo@ @NotFound@: "
							+ businessPartner.getValue() + " - " + businessPartner.getName()));
		}

		String taxId = bankAccount.getA_Ident_SSN();
		if (!Util.isEmpty(taxId)) {
			taxId = taxId.replace("-", "").trim();
			String taxIdType = taxId.substring(0, 1);
			taxId = leftPadding(taxId.substring(1), 12, "0", true);
			taxId = taxIdType + taxId;
		} else {
			addError(Msg.parseTranslation(Env.getCtx(),
					"@BPTaxID@ @NotFound@: "
							+ businessPartner.getValue() + " - " + businessPartner.getName()));
		}

		String amount = String.format("%.2f", check.getPayAmt().abs())
				.replace(".", "").replace(",", "");
		if (amount.length() > 13) {
			addError(Msg.parseTranslation(Env.getCtx(),
					"@PayAmt@ @Invalid@: "
							+ businessPartner.getValue() + " - " + businessPartner.getName()));
			return;
		}
		amount = leftPadding(amount, 13, "0", true);

		String name = processValue(bankAccount.getA_Name());
		if (!Optional.ofNullable(name).isPresent()) {
			addError(Msg.parseTranslation(Env.getCtx(),
					"@A_Name@ @NotFound@: "
							+ businessPartner.getValue() + " - " + businessPartner.getName()));
			return;
		}
		name = rightPadding(name, 35, " ", true);
		String lastNames = processValue(businessPartner.getName2());
		if (!Util.isEmpty(lastNames)) {
			name = rightPadding(name.trim() + SEPARATOR + lastNames.trim(), 35, " ", true);
		}

		String line = accountNo + SEPARATOR + taxId + SEPARATOR + amount + SEPARATOR + name + Env.NL;
		LOG.fine("Write Provincial payroll line");
		writeLine(line);
	}
}
