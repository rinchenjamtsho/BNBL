package com.pms.system.util;

import com.google.zxing.*;
import com.google.zxing.client.j2se.MatrixToImageWriter;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;

import java.io.ByteArrayOutputStream;
import java.util.HashMap;
import java.util.Map;

public class QRCodeUtil {

	public static byte[] generateQRCode(String text) throws Exception {

		QRCodeWriter writer = new QRCodeWriter();

		Map<EncodeHintType, Object> hints = new HashMap<>();

		// 🔥 HIGH ERROR CORRECTION (VERY IMPORTANT)
		hints.put(EncodeHintType.ERROR_CORRECTION, com.google.zxing.qrcode.decoder.ErrorCorrectionLevel.H);

		// 🔥 MARGIN (quiet zone)
		hints.put(EncodeHintType.MARGIN, 2);

		BitMatrix matrix = writer.encode(text, BarcodeFormat.QR_CODE, 800, // 🔥 increase size
				800, hints);

		ByteArrayOutputStream out = new ByteArrayOutputStream();
		MatrixToImageWriter.writeToStream(matrix, "PNG", out);

		return out.toByteArray();
	}
}