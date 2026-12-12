package com.example.data

import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.math.roundToInt

object BillFormatters {

    private val ENG_MONTHS = listOf(
        "January", "February", "March", "April", "May", "June",
        "July", "August", "September", "October", "November", "December"
    )

    private val HINDI_MONTHS = listOf(
        "जनवरी", "फरवरी", "मार्च", "अप्रैल", "मई", "जून",
        "जुलाई", "अगस्त", "सितम्बर", "अक्टूबर", "नवम्बर", "दिसम्बर"
    )

    fun formatMonthName(ym: String): String {
        val parts = ym.split("-")
        if (parts.size != 2) return ym
        val m = parts[1].toIntOrNull() ?: return ym
        val name = ENG_MONTHS.getOrNull(m - 1) ?: parts[1]
        return "$name ${parts[0]}"
    }

    fun formatHindiMonth(ym: String): String {
        val parts = ym.split("-")
        if (parts.size != 2) return ""
        val m = parts[1].toIntOrNull() ?: return ""
        return HINDI_MONTHS.getOrNull(m - 1) ?: ""
    }

    fun formatDocxDate(iso: String): String {
        val parts = iso.split("-")
        if (parts.size != 3) return iso
        return "${parts[2]}/${parts[1]}/${parts[0]}"
    }

    fun formatShortDate(iso: String): String {
        val parts = iso.split("-")
        if (parts.size != 3) return iso
        return "${parts[2]}-${parts[1]}-${parts[0].takeLast(2)}"
    }

    fun autoCalculateSlab(depTime: String, returnArrTime: String): Double? {
        val d = depTime.split(":")
        val a = returnArrTime.split(":")
        if (d.size < 2 || a.size < 2) return null
        val dh = d[0].toIntOrNull() ?: return null
        val dm = d[1].toIntOrNull() ?: return null
        val ah = a[0].toIntOrNull() ?: return null
        val am = a[1].toIntOrNull() ?: return null
        var mins = (ah * 60 + am) - (dh * 60 + dm)
        if (mins < 0) mins += 24 * 60
        val hrs = mins / 60.0
        return when {
            hrs > 12.0 -> 1.0
            hrs >= 6.0 -> 0.7
            else -> 0.3
        }
    }

    fun numberToIndianWords(amount: Double): String {
        var n = amount.roundToInt()
        if (n <= 0) return "Rupees Zero Only"
        val ones = arrayOf(
            "", "One", "Two", "Three", "Four", "Five", "Six", "Seven", "Eight", "Nine",
            "Ten", "Eleven", "Twelve", "Thirteen", "Fourteen", "Fifteen", "Sixteen",
            "Seventeen", "Eighteen", "Nineteen"
        )
        val tens = arrayOf("", "", "Twenty", "Thirty", "Forty", "Fifty", "Sixty", "Seventy", "Eighty", "Ninety")
        fun under100(x: Int): String = if (x < 20) ones[x] else tens[x / 10] + if (x % 10 != 0) " ${ones[x % 10]}" else ""
        fun group(x: Int): String = if (x >= 100) "${ones[x / 100]} Hundred ${under100(x % 100)}".trim() else under100(x)

        val sb = StringBuilder()
        val units = listOf("Crore" to 10000000, "Lakh" to 100000, "Thousand" to 1000, "" to 1)
        for ((label, v) in units) {
            val q = n / v
            if (q > 0) {
                sb.append(group(q))
                if (label.isNotEmpty()) sb.append(" ").append(label)
                sb.append(" ")
                n %= v
            }
        }
        return "Rupees ${sb.toString().trim()} Only"
    }

    fun numberToUpperWordsNoRupees(amount: Double): String =
        numberToIndianWords(amount)
            .removePrefix("Rupees ")
            .removeSuffix(" Only")
            .uppercase()

    private fun esc(s: String?): String = (s ?: "")
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&#39;")

    private fun formatAmt(v: Double): String {
        val rounded = v.roundToInt()
        return if (kotlin.math.abs(v - rounded) < 0.005) "$rounded" else String.format("%.2f", v)
    }

    private sealed class Ga31RowItem {
        data class Ta(val item: TaEntry) : Ga31RowItem()
        data class Bd(val item: BreakdownEntry) : Ga31RowItem()
    }

    fun buildGa31TaHtml(
        profile: EmployeeProfile,
        month: String,
        taEntries: List<TaEntry>,
        breakdownEntries: List<BreakdownEntry>
    ): String {
        val rate = if (profile.dailyRate > 0) profile.dailyRate else 625.0
        val yearOnly = month.split("-").firstOrNull() ?: "2026"
        val monthNameEng = formatMonthName(month).split(" ").firstOrNull()?.uppercase() ?: month
        val monthNameHin = formatHindiMonth(month)

        val c70 = taEntries.count { kotlin.math.abs(it.slab - 0.7) < 0.01 }
        val c30 = taEntries.count { kotlin.math.abs(it.slab - 0.3) < 0.01 }
        val c100 = taEntries.count { kotlin.math.abs(it.slab - 1.0) < 0.01 } + breakdownEntries.size

        val r70 = rate * 0.7
        val r30 = rate * 0.3
        val r100 = rate

        val sum70 = (r70 * c70).roundToInt()
        val sum30 = (r30 * c30).roundToInt()
        val sum100 = (r100 * c100).roundToInt()
        val grandTotalRounded = sum70 + sum30 + sum100

        val allDates = (taEntries.map { it.date } + breakdownEntries.map { it.date }).distinct().sorted()
        val rows = buildList {
            allDates.forEach { dt ->
                taEntries.filter { it.date == dt }.forEach { add(Ga31RowItem.Ta(it)) }
                breakdownEntries.filter { it.date == dt }.forEach { add(Ga31RowItem.Bd(it)) }
            }
        }

        val totalRows = maxOf(rows.size, 1)
        val summaryStartIdx = if (rows.size > 5) maxOf(rows.size - 5, 0) else 0
        val summarySpan = maxOf(rows.size - summaryStartIdx, 1)

        val summaryHtml = """
            <div style="text-align:left;font-size:10px;line-height:1.35;padding:3px 4px;">
              <div style="text-align:center;font-weight:bold;text-decoration:underline;margin-bottom:2px;">SUMMARY</div>
              <div style="font-size:9px;margin-bottom:2px;">Round off (Rate ₹${formatAmt(rate)})</div>
              <div>${c70.toString().padStart(2, '0')} DAYS 70% &nbsp; ${String.format("%.2f", r70)}*$c70 = <b>$sum70/-</b></div>
              <div>${c30.toString().padStart(2, '0')} DAYS 30% &nbsp; ${String.format("%.2f", r30)}*$c30 = <b>$sum30/-</b></div>
              <div>${c100.toString().padStart(2, '0')} DAYS 100% ${formatAmt(r100)}*$c100 = <b>$sum100/-</b></div>
            </div>
        """.trimIndent()

        val bodyHtml = if (rows.isEmpty()) {
            """
            <tr>
              <td colspan="10" style="padding:26px;color:#555;font-size:12px;">No TA journey entries added for ${esc(monthNameEng)} ${esc(yearOnly)}.</td>
              <td colspan="2" style="vertical-align:top;">$summaryHtml</td>
            </tr>
            """.trimIndent()
        } else {
            rows.mapIndexed { idx, row ->
                val rightCols = when {
                    idx < summaryStartIdx -> "<td></td><td></td>"
                    idx == summaryStartIdx -> """<td colspan="2" rowspan="$summarySpan" style="vertical-align:middle;background:#fff;">$summaryHtml</td>"""
                    else -> ""
                }
                val kmVerticalCell = if (idx == 0) {
                    """<td rowspan="$totalRows" style="writing-mode:vertical-rl;transform:rotate(180deg);font-weight:bold;letter-spacing:1px;padding:6px 2px;font-size:10px;">OUT SIDE 8 KM</td>"""
                } else ""

                when (row) {
                    is Ga31RowItem.Bd -> {
                        val b = row.item
                        val bdAmt = if (b.amount > 0) b.amount else rate
                        """
                        <tr>
                          <td style="white-space:nowrap;"><b>${esc(formatDocxDate(b.date))}</b></td>
                          <td style="line-height:1.25;"><b>${esc(b.vehicle.ifBlank { "B/D" })}</b></td>
                          <td>${esc(b.time.ifBlank { "—" })}</td>
                          <td>—</td>
                          <td><b>${esc(b.place)}</b></td>
                          <td>—</td>
                          $kmVerticalCell
                          <td><b>100%</b></td>
                          <td style="text-align:left;padding:3px 5px;font-size:10px;"><b>${esc(b.purpose)}</b></td>
                          <td style="white-space:nowrap;"><b>${formatAmt(bdAmt)}/-</b></td>
                          $rightCols
                        </tr>
                        """.trimIndent()
                    }
                    is Ga31RowItem.Ta -> {
                        val x = row.item
                        val rowAmt = rate * x.slab
                        """
                        <tr>
                          <td style="white-space:nowrap;"><b>${esc(formatDocxDate(x.date))}</b></td>
                          <td style="line-height:1.25;">${esc(x.outTrain)}<br>${esc(x.retTrain)}</td>
                          <td style="line-height:1.25;">${esc(x.outDep.ifBlank { "—" })}<br>${esc(x.retDep.ifBlank { "—" })}</td>
                          <td style="line-height:1.25;">${esc(x.outArr.ifBlank { "—" })}<br>${esc(x.retArr.ifBlank { "—" })}</td>
                          <td style="line-height:1.25;"><b>${esc(x.outFrom)}</b><br><b>${esc(x.retFrom)}</b></td>
                          <td style="line-height:1.25;"><b>${esc(x.outTo)}</b><br><b>${esc(x.retTo)}</b></td>
                          $kmVerticalCell
                          <td><b>${x.percent}%</b></td>
                          <td style="text-align:left;padding:3px 5px;font-size:10px;">${esc(x.purpose.ifBlank { "OHE MAINTENANCE WORK" })}</td>
                          <td style="white-space:nowrap;"><b>${formatAmt(rowAmt)}/-</b></td>
                          $rightCols
                        </tr>
                        """.trimIndent()
                    }
                }
            }.joinToString("\n")
        }

        val empNameUpper = esc(profile.name.ifBlank { "____________________" }.uppercase())
        val empNameHin = esc(profile.nameHindi.ifBlank { profile.name.ifBlank { "____________________" } })
        val desigUpper = esc(profile.desig.ifBlank { "____________________" }.uppercase())
        val branchUpper = esc(profile.branch.ifBlank { "TRD" }.uppercase())
        val divUpper = esc(profile.division.ifBlank { "________" }.uppercase())
        val hqUpper = esc(profile.hq.ifBlank { "________" }.uppercase())
        val pfUpper = esc(profile.empid.ifBlank { "—" }.uppercase())

        val body = """
          <div style="font-size:9.5px;display:flex;justify-content:space-between;align-items:flex-start;margin-bottom:2px;">
            <div style="font-weight:bold;">
              जी.ए.31 एस आर सी / जी 1677 / जी 69 एफ / जी 69 एफ / ए<br>
              GA 31 SRC / G 1677 / G 69 F / G 69 F/A
            </div>
            <div style="text-align:center;flex:1;">
              <div style="font-size:15px;font-weight:bold;letter-spacing:0.4px;">यात्रा भत्ता जर्नल &nbsp; TRAVELLING ALLOWANCE JOURNAL</div>
              <div style="font-size:12px;font-weight:bold;margin-top:1px;">पश्चिम मध्य रेलवे / West Central Railway</div>
            </div>
            <div style="text-align:right;font-size:10px;">
              नियम जिससे शासित है / Rule by which governed<br>
              <span class="dotted-fill" style="min-width:110px;">RAILWAY ACT</span>
            </div>
          </div>

          <div style="font-size:11px;margin:4px 0 3px;display:flex;justify-content:space-between;flex-wrap:wrap;gap:6px;">
            <div>शाखा / Branch <span class="dotted-fill" style="min-width:85px;">$branchUpper</span></div>
            <div>मंडल/जिला / Division/District <span class="dotted-fill" style="min-width:110px;">$divUpper</span></div>
            <div>मुख्यालय / Headquarters <span class="dotted-fill" style="min-width:140px;">$hqUpper</span></div>
          </div>

          <div style="font-size:11px;line-height:1.45;margin-bottom:3px;">
            <div>
              <span class="dotted-fill" style="min-width:210px;">$empNameHin</span>
              द्वारा किये गये कार्यों का जर्नल, जिनके बारे में
              <span class="dotted-fill" style="min-width:95px;">${esc(monthNameHin)}</span>
              <span class="dotted-fill" style="min-width:55px;">${esc(yearOnly)}</span>
              के लिये भत्ता मांगा गया है ।
            </div>
            <div>
              Journal of duties performed by
              <span class="dotted-fill" style="min-width:225px;">$empNameUpper</span>
              for which allowance for
              <span class="dotted-fill" style="min-width:110px;">${esc(monthNameEng)}</span>
              <span class="dotted-fill" style="min-width:55px;">${esc(yearOnly)}</span>
              is claimed.
            </div>
          </div>

          <div style="font-size:11px;margin-bottom:5px;display:flex;justify-content:space-between;flex-wrap:wrap;gap:8px;">
            <div>पदनाम / Designation <span class="dotted-fill" style="min-width:150px;">$desigUpper</span></div>
            <div>वेतन / Pay <span class="dotted-fill" style="min-width:95px;">${esc(profile.basicPay.ifBlank { "—" })}/-</span></div>
            <div>PF NO. <span class="dotted-fill" style="min-width:130px;">$pfUpper</span></div>
          </div>

          <table class="rail-table">
            <thead>
              <tr>
                <th rowspan="2" style="width:66px;">माह और तारीख<br>Month &amp; Date</th>
                <th rowspan="2" style="width:82px;">गाड़ी का क्रमांक<br>Train No.</th>
                <th rowspan="2" style="width:46px;">प्रस्थान समय<br>Time Left</th>
                <th rowspan="2" style="width:46px;">आगमन समय<br>Time Arrived</th>
                <th colspan="2">स्टेशन / Station</th>
                <th rowspan="2" style="width:26px;">कि.मी.<br>Kms.</th>
                <th rowspan="2" style="width:42px;">दिन/रात<br>Day/Night</th>
                <th rowspan="2">यात्रा का उद्देश्य<br>Object of Journey</th>
                <th rowspan="2" style="width:56px;">दर<br>Rate</th>
                <th rowspan="2" style="width:115px;font-size:9px;">दूरी जिसके लिये प्राइवेट / सार्वजनिक सवारी का उपयोग किया गया<br>Distance for which Private/Public conveyance is used</th>
                <th rowspan="2" style="width:95px;font-size:9px;">दूरी-अनुसूची के मद 20 का संदर्भ<br>Reference to Item 20 in Schedule of Distance</th>
              </tr>
              <tr>
                <th style="width:54px;">से<br>From</th>
                <th style="width:54px;">तक<br>To</th>
              </tr>
              <tr style="font-size:9.5px;background:#f8fafc;">
                <th>1</th><th>2</th><th>3</th><th>4</th><th>5</th><th>6</th><th>7</th><th>8</th><th>9</th><th>10</th><th>11</th><th>12</th>
              </tr>
            </thead>
            <tbody>
              $bodyHtml
              <tr>
                <td colspan="9" style="text-align:left;padding:5px 8px;font-weight:bold;font-size:10.5px;">
                  IN WORDS: ${esc(numberToUpperWordsNoRupees(grandTotalRounded.toDouble()))}
                </td>
                <td style="white-space:nowrap;text-align:center;padding:5px 4px;font-weight:bold;font-size:11px;">
                  total=$grandTotalRounded
                </td>
                <td colspan="2"></td>
              </tr>
            </tbody>
          </table>

          <div class="sign-block" style="margin-top:8px;font-size:9.8px;line-height:1.35;">
            <p style="margin:0 0 3px;text-align:justify;">
              मैं प्रमाणित करता हूं कि उपर्युक्त <span class="dotted-fill" style="min-width:155px;">$empNameHin</span> उस अवधि के दौरान, जिसके लिये इस बिल में भत्ता मांगा गया है रेलवे के कार्य से ड्यूटी पर मुख्यालय स्टेशन से बाहर गया था । इस अधिकारी ने रेलमार्ग/समुद्रमार्ग/सड़क-वाहन/वायुमार्ग से यात्रा की और इसे मुफ्त पास या सरकारी स्थानीय निधि या भारत सरकार के खर्च पर यात्रा करने की सुविधा दी गयी/नही दी गयी थी । मैं प्रमाणित करता हूं कि ड्यूटी पास पर की गयी यात्रा तथा विराम के बारे में जिसके लिये इस बिल में यात्रा भत्ता / दैनिक भत्ता मांगा गया हैं, किसी भी स्त्रोत से कोई यात्रा भत्ता / दैनिक भत्ता या अन्य पारिश्रमिक नहीं लिया गया है ।
            </p>
            <p style="margin:0 0 24px;text-align:justify;">
              I hereby certify that above mentioned <span class="dotted-fill" style="min-width:165px;">$empNameUpper</span> was absent on duty from his headquarter’s station during the period charged for in this bill on railway business and that the officer performed the journey by Rail/Sea/Road/Air and was allowed/not allowed Free Pass or Locomotion at the Expenses of Government Local Fund or Govt. of India. I certify that no TA/DA or any other remuneration has been drawn from any other source in respect of the journeys performed on Duty Pass and also for the halts for which TA/DA has been claimed in this bill.
            </p>
            <div style="display:flex;justify-content:space-between;align-items:flex-start;gap:12px;text-align:center;font-size:10px;margin-bottom:6px;">
              <div style="flex:1;">......................................................<br><b>प्रति हस्ताक्षरित / Countersigned</b></div>
              <div style="flex:1;">......................................................<br><b>नियंत्रक अधिकारी / Controlling Officer</b></div>
              <div style="flex:1;">......................................................<br><b>कार्यालय-प्रमुख / Head of Office</b></div>
              <div style="flex:1;">......................................................<br><b>भत्ता मांगने वाले अधिकारी का हस्ताक्षर</b><br><b>Signature of Officer Claiming T.A.</b></div>
            </div>
            <div style="font-size:9px;line-height:1.3;border-top:1px dashed #666;padding-top:3px;">
              <b>टिप्पणी :-</b> किसी एक रेलवे से दूसरी रेलवे पर स्थानान्तरण होने पर यात्रा भत्ता बिल पर यह प्रमाणित किया जाना चाहिये कि मुफ्त पास या सरकारी खर्च पर यात्रा करने की सुविधा दी गयी थी या न<br>
              <b>Note :-</b> On transfer from one Railway to another, certificate whether or not a Free Pass or Locomotion at Government Expenses was allowed or not should be recorded on T.A. Bills.
            </div>
          </div>
        """.trimIndent()

        return wrapOfficialHtml("Railway TA Journal (GA 31) - $month", body)
    }

    fun buildConveyanceHtml(
        profile: EmployeeProfile,
        month: String,
        convEntries: List<ConveyanceEntry>
    ): String {
        val total = convEntries.sumOf { it.amount * if (it.includeReturn) 2 else 1 }
        val modeLabel = convEntries.firstOrNull()?.mode ?: "Bus / Road"
        val yearOnly = month.split("-").firstOrNull() ?: "2026"
        val monthNameOnly = formatMonthName(month).split(" ").firstOrNull() ?: month

        val rowsHtml = if (convEntries.isEmpty()) {
            """<tr><td colspan="7" style="padding:20px;color:#666;">No conveyance entries for ${esc(month)}.</td></tr>"""
        } else {
            convEntries.mapIndexed { idx, x ->
                val outRow = """
                    <tr>
                      <td ${if (x.includeReturn) """rowspan="2"""" else ""}><b>${idx + 1}</b></td>
                      <td>${esc(formatShortDate(x.date))}</td>
                      <td>${esc(x.fromStn)}</td>
                      <td>${esc(x.toStn)}</td>
                      <td>${esc(x.purpose)}</td>
                      <td>${esc(x.km)}</td>
                      <td>${x.amount.roundToInt()}/-</td>
                    </tr>
                """.trimIndent()
                val retRow = if (x.includeReturn) {
                    """
                    <tr>
                      <td>— || —</td>
                      <td>${esc(x.toStn)}</td>
                      <td>${esc(x.fromStn)}</td>
                      <td>— वापसी —</td>
                      <td>${esc(x.km)}</td>
                      <td>${x.amount.roundToInt()}/-</td>
                    </tr>
                    """.trimIndent()
                } else ""
                outRow + "\n" + retRow
            }.joinToString("\n")
        }

        val nameLabel = esc(profile.nameHindi.ifBlank { profile.name.ifBlank { "—" } })
        val body = """
          <div style="text-align:center;margin-bottom:8px;">
            <h2 style="margin:0;font-size:18px;">अनुषंगिक बिल (CONVEYANCE BILL)</h2>
          </div>
          <table class="emp-meta" style="width:100%;margin-bottom:8px;">
            <tr>
              <td style="width:55%;"><b>कर्मचारी का नाम :</b> $nameLabel</td>
              <td style="width:45%;"><b>पदनाम :</b> ${esc(profile.desig.ifBlank { "—" })}</td>
            </tr>
            <tr>
              <td><b>कार्यालय :</b> ${esc(profile.hq.ifBlank { "SSE/TRD/NSZ" })}</td>
              <td><b>वेतनमान रु. :</b> ${esc(profile.payScale.ifBlank { "Level-4 / 2400/-" })}</td>
            </tr>
            <tr>
              <td><b>वेतन :</b> ₹${esc(profile.basicPay.ifBlank { "—" })}</td>
              <td><b>अनुषंगिक बिल माह :</b> ${esc(monthNameOnly)} ${esc(yearOnly)}</td>
            </tr>
            <tr>
              <td colspan="2"><b>मोड ऑफ कन्वेयंस :</b> ${esc(modeLabel)}</td>
            </tr>
          </table>
          <table class="rail-table">
            <thead>
              <tr>
                <th style="width:42px;">क्र.</th>
                <th style="width:88px;">दिनांक</th>
                <th style="width:95px;">कहाँ से</th>
                <th style="width:95px;">कहाँ तक</th>
                <th>यात्रा का उद्देश्य</th>
                <th style="width:75px;">दूरी कि.मी.</th>
                <th style="width:85px;">राशि रु.पै.</th>
              </tr>
            </thead>
            <tbody>
              $rowsHtml
              <tr>
                <td colspan="4" rowspan="2" style="text-align:left;vertical-align:top;padding:8px;">
                  <div style="border:1px solid #333;padding:6px 10px;display:inline-block;font-size:11px;">
                    <b>Movement Verified</b><br>By .........................
                  </div>
                </td>
                <td colspan="2" style="text-align:left;padding:6px;"><b>कुल शब्दों में :</b> ${esc(numberToIndianWords(total))}</td>
                <td><b>${total.roundToInt()}/-</b></td>
              </tr>
              <tr>
                <td colspan="2" style="text-align:right;font-weight:bold;padding:6px;">योग ₹</td>
                <td style="font-weight:bold;font-size:13px;">${total.roundToInt()}/-</td>
              </tr>
            </tbody>
          </table>
          <div class="sign-block" style="margin-top:14px;font-size:12px;">
            <p style="margin:0 0 3px;">प्रमाणित किया जाता है कि मैंने उपर्युक्त व्यय का प्रत्यक्ष भुगतान रेल सेवा के लिए किया है।</p>
            <p style="margin:0 0 28px;">मांगी गयी रकम प्रत्यक्ष खर्च है और यह व्यय आवश्यक तथा अनिवार्य है।</p>
            <div style="display:flex;justify-content:space-between;align-items:flex-end;">
              <div style="font-weight:bold;">प्रति हस्ताक्षरित</div>
              <div style="min-width:220px;text-align:left;line-height:1.5;">
                <b>हस्ताक्षर :</b> _____________________<br>
                <b>नाम :</b> $nameLabel<br>
                <b>पदनाम :</b> ${esc(profile.desig.ifBlank { "—" })}<br>
                <b>विभाग :</b> ${esc(profile.hq.ifBlank { "TRD/NSZ" })}
              </div>
            </div>
          </div>
        """.trimIndent()

        return wrapOfficialHtml("Railway Conveyance Bill - $month", body)
    }

    fun buildScannedPhotoHtml(
        profile: EmployeeProfile,
        month: String,
        photoFilePath: String
    ): String {
        val file = File(photoFilePath)
        val body = if (photoFilePath.isBlank() || !file.exists()) {
            """<div style="padding:30px;text-align:center;color:#555;font-size:14px;">Koi scanned bill photo nahi mili. Home → Photo Scan Print me jakar photo upload karein.</div>"""
        } else {
            val base64 = Base64.encodeToString(file.readBytes(), Base64.NO_WRAP)
            """
            <div style="text-align:center;padding:8px;">
              <div style="font-size:13px;font-weight:bold;margin-bottom:8px;">
                SCANNED RAILWAY BILL SHEET — ${esc(profile.name.uppercase())} (${esc(formatMonthName(month).uppercase())})
              </div>
              <img src="data:image/jpeg;base64,$base64" style="max-width:100%;max-height:185mm;border:1px solid #000;" />
            </div>
            """.trimIndent()
        }
        return wrapOfficialHtml("Scanned Railway Bill - $month", body)
    }

    private fun wrapOfficialHtml(title: String, bodyHtml: String): String = """
        <!DOCTYPE html>
        <html lang="en">
        <head>
          <meta charset="UTF-8" />
          <meta name="viewport" content="width=device-width, initial-scale=1.0" />
          <title>${esc(title)}</title>
          <style>
            * { box-sizing: border-box; }
            body {
              font-family: 'Times New Roman', serif;
              color: #000;
              background: #fff;
              margin: 0;
              padding: 10px;
            }
            .sheet { min-width: 900px; width: 100%; }
            table.rail-table { border-collapse: collapse; width: 100%; font-size: 10.5px; line-height: 1.25; }
            table.rail-table th, table.rail-table td { border: 1px solid #000; padding: 3px 4px; text-align: center; vertical-align: middle; }
            table.rail-table th { background-color: #ffffff; color: #000; font-weight: bold; }
            table.emp-meta td { border: 0; text-align: left; padding: 4px 6px; font-size: 13px; }
            .dotted-fill { display: inline-block; border-bottom: 1px dotted #000; padding: 0 10px; font-weight: bold; text-align: center; }
            @media print {
              .sheet { min-width: 0; width: 100%; }
              .sign-block { break-inside: avoid; }
              @page { size: A4 landscape; margin: 7mm 8mm; }
            }
          </style>
        </head>
        <body>
          <div class="sheet">$bodyHtml</div>
        </body>
        </html>
    """.trimIndent()

    fun buildBackupJson(
        activeMonth: String,
        profile: EmployeeProfile,
        taEntries: List<TaEntry>,
        breakdownEntries: List<BreakdownEntry>,
        convEntries: List<ConveyanceEntry>,
        depotLists: List<DepotRateList>,
        diaryEntries: List<DiaryEntry>
    ): String {
        val root = JSONObject()
        root.put("month", activeMonth)
        root.put("activeDepotId", profile.activeDepotId)
        root.put("profile", JSONObject().apply {
            put("name", profile.name)
            put("nameHindi", profile.nameHindi)
            put("desig", profile.desig)
            put("empid", profile.empid)
            put("payLevel", profile.payLevel)
            put("rate", profile.dailyRate.toString())
            put("basic", profile.basicPay)
            put("payScale", profile.payScale)
            put("branch", profile.branch)
            put("hq", profile.hq)
            put("division", profile.division)
        })

        val allMonths = (taEntries.map { it.month } + breakdownEntries.map { it.month } + convEntries.map { it.month }).distinct()
        val recordsObj = JSONObject()
        allMonths.forEach { m ->
            val recObj = JSONObject()
            recObj.put("ta", JSONArray().apply {
                taEntries.filter { it.month == m }.forEach { x ->
                    put(JSONObject().apply {
                        put("date", x.date)
                        put("km", x.km)
                        put("slab", x.slab)
                        put("percent", x.percent)
                        put("purpose", x.purpose)
                        put("amount", x.amount)
                        put("o", JSONArray(listOf(x.outTrain, x.outDep, x.outArr, x.outFrom, x.outTo)))
                        put("r", JSONArray(listOf(x.retTrain, x.retDep, x.retArr, x.retFrom, x.retTo)))
                    })
                }
            })
            recObj.put("breakdown", JSONArray().apply {
                breakdownEntries.filter { it.month == m }.forEach { b ->
                    put(JSONObject().apply {
                        put("date", b.date)
                        put("time", b.time)
                        put("vehicle", b.vehicle)
                        put("place", b.place)
                        put("purpose", b.purpose)
                        put("amount", b.amount)
                    })
                }
            })
            recObj.put("conv", JSONArray().apply {
                convEntries.filter { it.month == m }.forEach { c ->
                    put(JSONObject().apply {
                        put("date", c.date)
                        put("from", c.fromStn)
                        put("to", c.toStn)
                        put("mode", c.mode)
                        put("km", c.km)
                        put("amount", c.amount)
                        put("purpose", c.purpose)
                        put("includeReturn", c.includeReturn)
                    })
                }
            })
            recordsObj.put(m, recObj)
        }
        root.put("records", recordsObj)

        val depotsObj = JSONObject()
        depotLists.forEach { d ->
            depotsObj.put(d.id, JSONObject().apply {
                put("id", d.id)
                put("title", d.title)
                put("baseFrom", d.baseFrom)
                put("routes", JSONArray().apply {
                    d.routes.forEach { r ->
                        put(JSONObject().apply {
                            put("from", r.from)
                            put("to", r.to)
                            put("km", r.km)
                            put("day", r.day)
                            put("night", r.night)
                        })
                    }
                })
            })
        }
        root.put("depotLists", depotsObj)

        root.put("diaryEntries", JSONArray().apply {
            diaryEntries.forEach { d ->
                put(JSONObject().apply {
                    put("date", d.date)
                    put("tag", d.tag)
                    put("location", d.location)
                    put("note", d.note)
                })
            }
        })
        return root.toString(2)
    }
}
