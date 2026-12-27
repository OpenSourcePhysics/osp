/*
 * The org.opensourcephysics.media.core package defines the Open Source Physics
 * media framework for working with video and other media.
 *
 * Copyright (c) 2026  Douglas Brown and Wolfgang Christian.
 *
 * This is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 2 of the License, or
 * (at your option) any later version.
 *
 * This software is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this; if not, write to the Free Software
 * Foundation, Inc., 59 Temple Place, Suite 330, Boston MA 02111-1307 USA
 * or view the license online at http://www.gnu.org/copyleft/gpl.html
 *
 * For additional information and documentation on Open Source Physics,
 * please see <http://www.opensourcephysics.org/>.
 */
package org.opensourcephysics.media.core;

import java.awt.AlphaComposite;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.Shape;
import java.awt.geom.Line2D;
import java.awt.image.BufferedImage;
import java.awt.image.DataBufferInt;
import java.util.BitSet;
import java.util.TreeMap;

/**
 * A class to find the best match of a template image in a target image. The
 * match location is estimated to sub-pixel accuracy using a closed-form 2D
 * quadratic fit on the 3x3 neighborhood (with 1D parabolic fallback on borders
 * and linear searches).
 *
 * @author Douglas Brown
 * @version 1.0
 */
public class TemplateMatcher {

	// static constants
	private static final double LARGE_NUMBER = 1.0E10;

	// instance fields
	private BufferedImage original, template, working, match;
	private Shape mask;
	private int[] pixels, templateR, templateG, templateB;
	private boolean[] isPixelTransparent;
	private int[] targetPixels;
	private int[] activeOffset;
	private int[] activeR;
	private int[] activeG;
	private int[] activeB;
	private int cachedActiveWTest = -1;
	private int cachedTemplateLen = -1;
	private final double[] widthBuf = new double[1];
	private final double[] quadResult = new double[3]; // [dx, dy, peakWidth]
	private int wTemplate, hTemplate; // width and height of the template image
	private int wTarget, hTarget; // width and height of the target image
	private int wTest, hTest; // width and height of the tested image (in search rect)
	private double largeNumber = 1.0E20; // bigger than any expected difference
	private double peakHeight, peakWidth; // peak height and width of most recent match
	private int trimLeft, trimTop;
	private int[] alphas = new int[2]; // most recent alphas {input, original}
	private int index; // for AutoTracker--not used internally

	/**
	 * Constructs a TemplateMatcher object. If a mask shape is specified, then only
	 * pixels that are entirely inside the mask are included in the template.
	 *
	 * @param image     the image to match
	 * @param maskShape a shape to define inside pixels (may be null)
	 */
	public TemplateMatcher(BufferedImage image, Shape maskShape) {
		mask = maskShape;
		setTemplate(image);
	}

	/**
	 * Sets the template to be used for the next search. The new template dimensions
	 * must match those of the previous template.
	 *
	 * @param image the template image
	 */
	public void setTemplate(BufferedImage image) {
		boolean isARGB = (image.getType() == BufferedImage.TYPE_INT_ARGB);
		boolean isOK = (template != null && wTemplate == image.getWidth() && hTemplate == image.getHeight());
		if (!isARGB || !isOK) {
			original = ensureType(image, image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_ARGB);
			image = buildTemplate(original, 255, 0); // builds from scratch
		}
		template = image;
		pixels = getPixels(template);
		// set up rgb and transparency arrays for fast matching
		for (int i = pixels.length; --i >= 0;) {
			int val = pixels[i];
			templateR[i] = getRed(val);
			templateG[i] = getGreen(val);
			templateB[i] = getBlue(val);
			isPixelTransparent[i] = getAlpha(val) == 0;
		}
		invalidateActiveTemplate();
	}

	/**
	 * Gets the working image pixels used to generate the template.
	 *
	 * @return the working pixels array
	 */
	public int[] getWorkingPixels() {
		return getPixels(working);
	}

	/**
	 * Gets the template. Includes only pixels inside the mask.
	 *
	 * @return the template
	 */
	public BufferedImage getTemplate() {
		if (template == null) {
			template = buildTemplate(original, 255, 0); // builds from scratch
			setTemplate(template);
		}
		return template;
	}

	/**
	 * Builds the template from an input image. The input image dimensions must
	 * match the original. The input and original are overlaid onto the working
	 * image, from which the template is generated. Pixels that fall outside the
	 * mask are ignored in the template.
	 *
	 * @param image         the input image
	 * @param alphaInput    the opacity with which the input image is overlaid
	 *                      (0-255)
	 * @param alphaOriginal the opacity with which the original image is overlaid
	 *                      (0-255)
	 * @return the template
	 */
	public BufferedImage buildTemplate(BufferedImage image, int alphaInput, int alphaOriginal) {
		int w = image.getWidth();
		int h = image.getHeight();
		int nPixels = w * h;
		// return if image dimensions do not match original image
		if (original.getWidth() != w || original.getHeight() != h)
			return null;
		// return existing if both alphas are zero
		if (alphaInput == 0 && alphaOriginal == 0)
			return template != null ? template : original;
		// save alphas
		alphas[0] = alphaInput;
		alphas[1] = alphaOriginal;
		// set up argb input image
		BufferedImage input = ensureType(image, w, h, BufferedImage.TYPE_INT_ARGB);
		// create working image if needed
		working = ensureType(working, w, h, BufferedImage.TYPE_INT_ARGB);

		// set alpha of input and original and draw onto working
		Graphics2D gWorking = working.createGraphics();
		try {
			alphaInput = Math.max(0, Math.min(255, alphaInput));
			if (alphaInput > 0) {
				gWorking.setComposite(getComposite(alphaInput));
				gWorking.drawImage(input, 0, 0, null);
			}
			alphaOriginal = Math.max(0, Math.min(255, alphaOriginal));
			if (alphaOriginal > 0) {
				gWorking.setComposite(getComposite(alphaOriginal));
				gWorking.drawImage(original, 0, 0, null);
			}
		} finally {
			gWorking.dispose();
		}

		pixels = getWorkingPixels();

		// ensure template matches working
		if (template == null || w != wTemplate || h != hTemplate) {
			wTemplate = w;
			hTemplate = h;
			template = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
			templateR = new int[nPixels];
			templateG = new int[nPixels];
			templateB = new int[nPixels];
			isPixelTransparent = new boolean[nPixels];
		}

		if (mask != null) {
			// set pixels outside mask to transparent
			for (int i = nPixels; --i >= 0;) {
				boolean inside = true;
				// pixel is inside only if all corners are inside
				int x = i % wTemplate, y = i / wTemplate;
				for (int j = 0; j < 2; j++) {
					for (int k = 0; k < 2; k++) {
						inside = inside && mask.contains(x + j, y + k);
					}
				}
				if (!inside)
					pixels[i] = 0; // set alpha to zero (transparent)
			}
		}
		// trim transparent edges from template
		BitSet bsOpaque = getOpaqueBS(pixels, wTemplate, hTemplate);
		int firstOpaque = bsOpaque.nextSetBit(0);
		if (firstOpaque < 0) {
			trimTop = 0;
			trimLeft = 0;
			System.arraycopy(pixels, 0, getPixels(template), 0, nPixels);
			invalidateActiveTemplate();
			return template;
		}
		trimTop = firstOpaque / wTemplate;
		int trimBottom = hTemplate - 1 - (bsOpaque.length() - 1) / wTemplate;
		int trimRight = trimLeft = 0;
		// left edge
		outl: while (trimLeft < wTemplate) {
			for (int line = trimTop, wT = wTemplate, i = trimTop * wT + trimLeft; line < hTemplate; line++, i += wT) {
				if (bsOpaque.get(i))
					break outl;
			}
			trimLeft++;
		}
		// right edge
		outr: while ((trimLeft + trimRight) < wTemplate) {
			for (int line = 0, wT = wTemplate, i = wT - 1 - trimRight; line < hTemplate; line++, i += wT) {
				if (bsOpaque.get(i))
					break outr;
			}
			trimRight++;
		}
		// reduce size of template if needed
		if (trimLeft + trimRight + trimTop + trimBottom == 0) {
			System.arraycopy(pixels, 0, getPixels(template), 0, nPixels);
		} else {
			int w0 = wTemplate;
			wTemplate -= (trimLeft + trimRight);
			hTemplate -= (trimTop + trimBottom);
			wTemplate = Math.max(wTemplate, 1);
			hTemplate = Math.max(hTemplate, 1);
			int len = wTemplate * hTemplate;
			templateR = new int[len];
			templateG = new int[len];
			templateB = new int[len];
			isPixelTransparent = new boolean[len];
			template = new BufferedImage(wTemplate, hTemplate, BufferedImage.TYPE_INT_ARGB);
			transferPixels(pixels, trimLeft, trimTop, w0, getPixels(template), wTemplate, hTemplate);
			pixels = new int[len];
		}
		invalidateActiveTemplate();
		return template;
	}

	/**
	 * Gets the alphas used to build the most recent template.
	 *
	 * @return int[] {alphaInput, alphaOriginal}
	 */
	public int[] getAlphas() {
		return alphas;
	}

	/**
	 * Sets the index.
	 *
	 * @param index the index
	 */
	public void setIndex(int index) {
		this.index = index;
	}

	/**
	 * Gets the index. Note: index is not set internally, but only with calls to
	 * setIndex().
	 *
	 * @return the index
	 */
	public int getIndex() {
		return index;
	}

	/**
	 * Sets the working image pixels used to generate the template.
	 *
	 * @param pixels int[] of pixels
	 */
	public void setWorkingPixels(int[] pixels) {
		if (pixels != null && pixels.length == wTemplate * hTemplate) {
			int[] p = getWorkingPixels();
			if (p != pixels)
				System.arraycopy(pixels, 0, p, 0, p.length);
		}
	}

	/**
	 * Gets the template location at which the best match occurs in a rectangle. May
	 * return null.
	 * 
	 * Template matching process:
	 * 
	 * 1. At each test position in the search area, find the RGB square deviation
	 * ("RGBSqD": sum of squares of rgb differences of all pixels) between the
	 * template and video image. Note that the RGBSqD is zero for a perfect match
	 * and larger for poorer matches.
	 * 
	 * 2. Determine the average RGBSqD for all test positions.
	 * 
	 * 3. Define the position for which the RGBSqD is minimum as the "working" best
	 * match. Define the peak height ("PH") of this match to be PH =
	 * (avgRGBSqD/matchRGBSqD)-1. Note that the PH may vary from zero to infinity.
	 * 
	 * 4. If the PH exceeds the "Automark" setting, the match is deemed to be a good
	 * one (i.e., significantly better than average).
	 * 
	 * 5. For sub-pixel accuracy, fit a 9-point parabola to the RGBSqD of the best
	 * match and its immediate neighbors.
	 * 
	 * 6. The final best match (sub-pixel) is the position of the minimum of the
	 * polynomial fit.
	 * 
	 * 7. The curvature of the parabolic fit is used to explicitly estimate the
	 * uncertainty of the fit. If uncertainty > 1 pixel then the peak height is
	 * divided by that uncertainty. This assures that very wide fits are not treated
	 * as good fits.
	 *
	 * @param target     the image to search
	 * @param searchRect the rectangle to search within the target image
	 * @param searchPts  optional [x, y] points to search within the rectangle (may
	 *                   be null)
	 * @param x0         x-coordinate of a point on the search line (kept for API
	 *                   compatibility)
	 * @param y0         y-coordinate of a point on the search line (kept for API
	 *                   compatibility)
	 * @param theta      angle of the line, ignored if searchPts is null
	 * @return the optimized template location at which the best match, if any, is
	 *         found
	 */
	@SuppressWarnings("null")
	public TPoint getMatchLocation(BufferedImage target, Rectangle searchRect, int[][] searchPts, double x0, double y0,
			double theta) {
		boolean isLinear = searchPts != null;
		wTarget = target.getWidth();
		hTarget = target.getHeight();

		// determine insets needed to accommodate template
		int left = wTemplate / 2;
		int top = hTemplate / 2;
		int right = left + (wTemplate % 2);
		int bottom = top + (hTemplate % 2);

		// clamp search bounds locally without mutating caller's searchRect

		int sx = Math.max(left, Math.min(wTarget - right, searchRect.x));
		int sy = Math.max(top, Math.min(hTarget - bottom, searchRect.y));
		int sw = Math.min(wTarget - sx - right, searchRect.width);
		int sh = Math.min(hTarget - sy - bottom, searchRect.height);
		if (sw <= 0 || sh <= 0) {
			peakHeight = Double.NaN;
			peakWidth = Double.NaN;
			return null;
		}
		// set up test pixels to search (rectangle plus template)
		int xMin = Math.max(0, sx - left);
		int xMax = Math.min(wTarget, sx + sw + right);
		int yMin = Math.max(0, sy - top);
		int yMax = Math.min(hTarget, sy + sh + bottom);
		wTest = xMax - xMin;
		hTest = yMax - yMin;
		int testLen = wTest * hTest;
		if (targetPixels == null || targetPixels.length < testLen) {
			targetPixels = new int[testLen];
		}
		if (target.getType() != BufferedImage.TYPE_INT_RGB && target.getType() != BufferedImage.TYPE_INT_ARGB) {
			target = ensureType(target, wTarget, hTarget, BufferedImage.TYPE_INT_RGB);
		}
		transferPixels(getPixels(target), xMin, yMin, wTarget, targetPixels, wTest, hTest);
		if (cachedActiveWTest != wTest || cachedTemplateLen != wTemplate * hTemplate) {
			buildActiveTemplate(wTest);
		}
		// find the point with the minimum difference squared
		double minDiffSq = largeNumber;
		int matchIndex = -1;
		int xMatch = -1;
		int yMatch = -1;
		double avgDiffSq = 0.0;
		int n = 0;
		if (isLinear) {
			for (int i = 0; i < searchPts.length; i++) {
				int px = searchPts[i][0];
				int py = searchPts[i][1];
				if (px < 0 || px >= sw || py < 0 || py >= sh) {
					continue;
				}
				double diffSq = getRGBDiffSquaredAtTestPoint(px, py);
				if (Double.isNaN(diffSq)) {
					continue;
				}
				avgDiffSq += diffSq;
				n++;
				if (diffSq < minDiffSq) {
					minDiffSq = diffSq;
					matchIndex = i;
					xMatch = px;
					yMatch = py;
				}
			}
		} else {
			for (int x = 0; x < sw; x++) {
				for (int y = 0; y < sh; y++) {
					double diffSq = getRGBDiffSquaredAtTestPoint(x, y);
					if (Double.isNaN(diffSq)) {
						continue;
					}
					avgDiffSq += diffSq;
					n++;
					if (diffSq < minDiffSq) {
						minDiffSq = diffSq;
						xMatch = x;
						yMatch = y;
					}
				}
			}
		}
		if (n == 0 || xMatch < 0) {
			peakHeight = Double.NaN;
			peakWidth = Double.NaN;
			return null;
		}
		avgDiffSq /= n;
		if (minDiffSq > 0.0) {
			peakHeight = avgDiffSq / minDiffSq - 1.0;
		} else if (avgDiffSq > 0.0) {
			peakHeight = Double.POSITIVE_INFINITY;
		} else {
			peakHeight = 0.0;
		}
		peakWidth = Double.NaN;
		double dx = 0.0;
		double dy = 0.0;
		if (peakHeight > 0.0 && !Double.isInfinite(peakHeight)) {
			if (isLinear && matchIndex > 0 && matchIndex < searchPts.length - 1) {
				int xPrev = searchPts[matchIndex - 1][0];
				int yPrev = searchPts[matchIndex - 1][1];
				int xNext = searchPts[matchIndex + 1][0];
				int yNext = searchPts[matchIndex + 1][1];
				double vMinus = getRGBDiffSquaredAtTestPoint(xPrev, yPrev);
				double vPlus = getRGBDiffSquaredAtTestPoint(xNext, yNext);
				if (!Double.isNaN(vMinus) && !Double.isNaN(vPlus)) {
					double dl = fitParabolaOffset(vMinus, minDiffSq, vPlus, widthBuf);
					double stepScale = 0.5 * Math.hypot(xNext - xPrev, yNext - yPrev);
					peakWidth = widthBuf[0];
					dx = dl * stepScale * Math.cos(theta);
					dy = dl * stepScale * Math.sin(theta);
				}
			} else if (xMatch > 0 && xMatch < sw - 1 && yMatch > 0 && yMatch < sh - 1) {
				if (fitQuadratic2D(xMatch, yMatch, minDiffSq, quadResult)) {
					dx = quadResult[0];
					dy = quadResult[1];
					peakWidth = quadResult[2];
				}
			} else {
				int validAxes = 0;
				double widthSum = 0.0;
				if (xMatch > 0 && xMatch < sw - 1) {
					double vMinus = getRGBDiffSquaredAtTestPoint(xMatch - 1, yMatch);
					double vPlus = getRGBDiffSquaredAtTestPoint(xMatch + 1, yMatch);
					if (!Double.isNaN(vMinus) && !Double.isNaN(vPlus)) {
						dx = fitParabolaOffset(vMinus, minDiffSq, vPlus, widthBuf);
						if (!Double.isNaN(widthBuf[0])) {
							widthSum += widthBuf[0];
							validAxes++;
						}
					}
				}
				if (yMatch > 0 && yMatch < sh - 1) {
					double vMinus = getRGBDiffSquaredAtTestPoint(xMatch, yMatch - 1);
					double vPlus = getRGBDiffSquaredAtTestPoint(xMatch, yMatch + 1);
					if (!Double.isNaN(vMinus) && !Double.isNaN(vPlus)) {
						dy = fitParabolaOffset(vMinus, minDiffSq, vPlus, widthBuf);
						if (!Double.isNaN(widthBuf[0])) {
							widthSum += widthBuf[0];
							validAxes++;
						}
					}
				}
				if (validAxes > 0) {
					peakWidth = widthSum / validAxes;
				}
			}
		}
		if (!Double.isNaN(peakWidth) && peakWidth > 1.0) {
			peakHeight /= peakWidth;
		}
		xMatch += sx - left - trimLeft;
		yMatch += sy - top - trimTop;
		refreshMatchImage(target, xMatch, yMatch);
		return new TPoint(xMatch + dx, yMatch + dy);
	}

	/**
	 * Gets the most recent match image.
	 *
	 * @return the best match image
	 */
	public BufferedImage getMatchImage() {
		return match;
	}

	/**
	 * Returns the width and height of the peak for the most recent match.
	 *
	 * @return double[2] {mean fit width, height}
	 */
	public double[] getMatchWidthAndHeight() {
		return new double[] { peakWidth, peakHeight };
	}

	/**
	 * Method to get the color value.
	 *
	 * @param a    0-255 alpha
	 * @param argb current color value
	 * @return the integer value
	 */
	public static int getValue(int a, int argb) {
		return (argb & 0xFFFFFF) | (a << 24);
	}

	/**
	 * Method to get the color value.
	 *
	 * @param a 0-255 alpha
	 * @param r 0-255 red
	 * @param g 0-255 green
	 * @param b 0-255 blue
	 * @return the integer value
	 */
	public static int getValue(int a, int r, int g, int b) {
		return (a << 24) + (r << 16) + (g << 8) + b;
	}

	/**
	 * Method to get the alpha component from a color value.
	 *
	 * @param value the color value
	 * @return 0-255 alpha component
	 */
	public static int getAlpha(int value) {
		return (value >> 24) & 0xff;
	}

	/**
	 * Method to get the red component from a color value.
	 *
	 * @param value the color value
	 * @return 0-255 red component
	 */
	public static int getRed(int value) {
		return (value >> 16) & 0xff;
	}

	/**
	 * Method to get the green component from a color value.
	 *
	 * @param value the color value
	 * @return 0-255 green component
	 */
	public static int getGreen(int value) {
		return (value >> 8) & 0xff;
	}

	/**
	 * Method to get the blue component from a color value.
	 *
	 * @param value the color value
	 * @return 0-255 blue component
	 */
	public static int getBlue(int value) {
		return value & 0xff;
	}

//_____________________________ private methods _______________________
	/**
	 * Builds compact opaque-pixel lookup arrays for the given test-image row
	 * stride.
	 */
	private void buildActiveTemplate(int stride) {
		int total = wTemplate * hTemplate;
		int count = 0;
		for (int tpt = 0; tpt < total; tpt++) {
			if (!isPixelTransparent[tpt]) {
				count++;
			}
		}
		if (activeOffset == null || activeOffset.length != count) {
			activeOffset = new int[count];
			activeR = new int[count];
			activeG = new int[count];
			activeB = new int[count];
		}
		int k = 0;
		for (int j = 0, tpt = 0; j < hTemplate; j++) {
			int rowOff = j * stride;
			for (int i = 0; i < wTemplate; i++, tpt++) {
				if (!isPixelTransparent[tpt]) {
					activeOffset[k] = rowOff + i;
					activeR[k] = templateR[tpt];
					activeG[k] = templateG[tpt];
					activeB[k] = templateB[tpt];
					k++;
				}
			}
		}
		cachedActiveWTest = stride;
		cachedTemplateLen = total;
	}

	/**
	 * Invalidates cached opaque-pixel offsets after template changes.
	 */
	private void invalidateActiveTemplate() {
		cachedActiveWTest = -1;
		cachedTemplateLen = -1;
	}

	/**
	 * Closed-form 3-point parabola fit at {-1, 0, +1}. Returns offset clamped to
	 * [-1, 1] and writes width to widthOut[0].
	 */
	private static double fitParabolaOffset(double vMinus, double vZero, double vPlus, double[] widthOut) {
		double denom = vMinus - 2.0 * vZero + vPlus;
		if (denom <= 1e-12) {
			widthOut[0] = Double.NaN;
			return 0.0;
		}
		double delta = 0.5 * (vMinus - vPlus) / denom;
		delta = Math.max(-1.0, Math.min(1.0, delta));
		widthOut[0] = (vZero >= 0.0) ? 2.0 * Math.sqrt(vZero / denom) : Double.NaN;
		return delta;
	}

	/**
	 * Closed-form least-squares 2D quadratic fit on the 3x3 neighborhood around
	 * (xMatch, yMatch). Writes [dx, dy, peakWidth] into out[0..2].
	 */
	private boolean fitQuadratic2D(int xMatch, int yMatch, double f00, double[] out) {
		double fmm = getRGBDiffSquaredAtTestPoint(xMatch - 1, yMatch - 1);
		double f0m = getRGBDiffSquaredAtTestPoint(xMatch, yMatch - 1);
		double fpm = getRGBDiffSquaredAtTestPoint(xMatch + 1, yMatch - 1);
		double fm0 = getRGBDiffSquaredAtTestPoint(xMatch - 1, yMatch);
		double fp0 = getRGBDiffSquaredAtTestPoint(xMatch + 1, yMatch);
		double fmp = getRGBDiffSquaredAtTestPoint(xMatch - 1, yMatch + 1);
		double f0p = getRGBDiffSquaredAtTestPoint(xMatch, yMatch + 1);
		double fpp = getRGBDiffSquaredAtTestPoint(xMatch + 1, yMatch + 1);
		if (Double.isNaN(fmm) || Double.isNaN(f0m) || Double.isNaN(fpm) || Double.isNaN(fm0) || Double.isNaN(fp0)
				|| Double.isNaN(fmp) || Double.isNaN(f0p) || Double.isNaN(fpp)) {
			out[0] = 0.0;
			out[1] = 0.0;
			out[2] = Double.NaN;
			return false;
		}
		double edges = fm0 + fp0 + f0m + f0p;
		double corners = fmm + fpm + fmp + fpp;
		double c0 = (5.0 * f00 + 2.0 * edges - corners) / 9.0;
		double cx = ((fpm - fmm) + (fp0 - fm0) + (fpp - fmp)) / 6.0;
		double cy = ((fmp - fmm) + (f0p - f0m) + (fpp - fpm)) / 6.0;
		double cxx = ((fmm - 2.0 * f0m + fpm) + (fm0 - 2.0 * f00 + fp0) + (fmp - 2.0 * f0p + fpp)) / 6.0;
		double cyy = ((fmm - 2.0 * fm0 + fmp) + (f0m - 2.0 * f00 + f0p) + (fpm - 2.0 * fp0 + fpp)) / 6.0;
		double cxy = (fmm - fpm - fmp + fpp) * 0.25;
		double hxx = 2.0 * cxx;
		double hyy = 2.0 * cyy;
		double det = hxx * hyy - cxy * cxy;
		if (hxx <= 1e-12 || det <= 1e-12) {
			out[0] = 0.0;
			out[1] = 0.0;
			out[2] = Double.NaN;
			return false;
		}
		double dx = (-hyy * cx + cxy * cy) / det;
		double dy = (cxy * cx - hxx * cy) / det;
		out[0] = Math.max(-1.0, Math.min(1.0, dx));
		out[1] = Math.max(-1.0, Math.min(1.0, dy));
// Principal-axis eigenvalues of the 2x2 Hessian H = [[2cxx, cxy], [cxy, 2cyy]]
		double halfTrace = 0.5 * (hxx + hyy);
		double halfDiff = 0.5 * (hxx - hyy);
		double radius = Math.hypot(halfDiff, cxy);
		double lambda1 = halfTrace + radius;
		double lambda2 = halfTrace - radius;
		if (c0 >= 0.0 && lambda1 > 1e-12 && lambda2 > 1e-12) {
			out[2] = Math.sqrt(c0 / lambda1) + Math.sqrt(c0 / lambda2);
		} else {
			out[2] = Double.NaN;
		}
		return true;
	}

	/**
	 * Refreshes the match image.
	 *
	 * @param target the matched image
	 * @param x      the match x-position
	 * @param y      the match y-position
	 */
	private void refreshMatchImage(BufferedImage target, int x, int y) {
		if (match == null || match.getWidth() != wTemplate || match.getHeight() != hTemplate) {
			match = new BufferedImage(wTemplate, hTemplate, BufferedImage.TYPE_INT_ARGB);
		}
		int[] matchPixels = getPixels(match);
		transferPixels(getPixels(target), x + trimLeft, y + trimTop, wTarget, matchPixels, wTemplate, hTemplate);
		for (int i = matchPixels.length; --i >= 0;) {
			matchPixels[i] = getValue(isPixelTransparent[i] ? 0 : 255, matchPixels[i]);
		}
	}

	/**
	 * Gets the total RGB difference squared between the template and test pixels at
	 * a specified test point. The test point is the point on the test image where
	 * the top left corner of the template is located.
	 *
	 * @param x the test point x-component
	 * @param y the test point y-component
	 */
	private double getRGBDiffSquaredAtTestPoint(int x, int y) {
		if (x < 0 || y < 0 || x + wTemplate > wTest || y + hTemplate > hTest) {
			return Double.NaN;
		}
		int xyoff = y * wTest + x;
		long diff = 0L;
		for (int k = 0, len = activeOffset.length; k < len; k++) {
			diff += getRGBDiffSquared(targetPixels[xyoff + activeOffset[k]], activeR[k], activeG[k], activeB[k]);
		}
		return diff;
	}

	/**
	 * Gets an array of points [x, y] that lie within pixels in a rectangle and
	 * along a line.
	 *
	 * @param searchRect the rectangle
	 * @param x0         the x-component of a point on the line
	 * @param y0         the y-component of a point on the line
	 * @param theta      the angle of the line
	 * @param lineSpread ignored, not yet implemented
	 * @return array of search points [x, y]
	 */
	public int[][] getSearchPoints(Rectangle searchRect, double x0, double y0, double theta, int lineSpread) {
		int sx = searchRect.x;
		int sy = searchRect.y;
		int sh = searchRect.height;
		int sw = searchRect.width;
		double slope = -Math.tan(theta);
		Line2D.Double line = new Line2D.Double();
		if (Math.abs(slope) > LARGE_NUMBER) { // vertical axis
			line.setLine(x0, y0, x0, y0 + 1);
		} else if (Math.abs(slope) < 1 / LARGE_NUMBER) { // horizontal axis
			line.setLine(x0, y0, x0 + 1, y0);
		} else {
			line.setLine(x0, y0, x0 + 1, y0 + slope);
		}
		double[] uxy = new double[3];
		double[] p1 = new double[2];
		double[] p2 = new double[] { Double.NaN, Double.NaN };
		double[] p = p1;
		if (getDistanceAndPointAtX(line, sx, uxy)) {
			p[0] = uxy[1];
			p[1] = uxy[2];
			if (p[1] >= sy && p[1] <= sy + sh) {
				p = p2;
			}
		}
		if (getDistanceAndPointAtX(line, sx + sw, uxy)) {
			p[0] = uxy[1];
			p[1] = uxy[2];
			if (p[1] >= sy && p[1] <= sy + sh) {
				if (p == p1) {
					p = p2;
				} else {
					p = null;
				}
			}
		}
		if (p != null) {
			if (getDistanceAndPointAtY(line, sy, uxy)) {
				p[0] = uxy[1];
				p[1] = uxy[2];
				if (p[0] >= sx && p[0] <= sx + sw) {
					if (p == p1) {
						p = p2;
					} else if (p1[0] != p2[0] || p1[1] != p2[1]) {
						p = null;
					}
				}
			}
			if (p == p2) {
				if (getDistanceAndPointAtY(line, sy + sh, uxy)) {
					p[0] = uxy[1];
					p[1] = uxy[2];
					if (p[0] >= sx && p[0] <= sx + sw) {
						if (p == p2 && (p1[0] != p2[0] || p1[1] != p2[1])) {
							p = null;
						}
					}
				}
			}
		}
		if (p != null)
			return null;
		if (p1[0] <= p2[0]) {
			line.setLine(p1[0], p1[1], p2[0], p2[1]);
		} else {
			line.setLine(p2[0], p2[1], p1[0], p1[1]);
		}
		int xMin = (int) Math.ceil(Math.min(p1[0], p2[0]));
		int xMax = (int) Math.floor(Math.max(p1[0], p2[0]));
		int yMin = (int) Math.ceil(Math.min(p1[1], p2[1]));
		int yMax = (int) Math.floor(Math.max(p1[1], p2[1]));
		TreeMap<Double, double[]> intersections = new TreeMap<>();
		for (int x = xMin; x <= xMax; x++) {
			if (getDistanceAndPointAtX(line, x, uxy))
				intersections.put(uxy[0], new double[] { uxy[1], uxy[2] });
		}
		for (int y = yMin; y <= yMax; y++) {
			if (getDistanceAndPointAtY(line, y, uxy))
				intersections.put(uxy[0], new double[] { uxy[1], uxy[2] });
		}
		int[][] pts = new int[intersections.size() - 1][2];
		int i = -1;
		double[] pxy = null;
		for (double[] next : intersections.values()) {
			if (pxy != null) {
				pts[i][0] = (int) ((pxy[0] + next[0]) / 2) - sx;
				pts[i][1] = (int) ((pxy[1] + next[1]) / 2) - sy;
			}
			pxy = next;
			i++;
		}
		return pts;
	}

	/**
	 * Gets the distance and point along a Line2D at a specified x.
	 */
	private static boolean getDistanceAndPointAtX(Line2D.Double line, double x, double[] uxy) {
		double dx = line.x2 - line.x1;
		if (dx == 0)
			return false;
		uxy[0] = (x - line.x1) / dx;
		uxy[1] = x;
		uxy[2] = line.y1 + uxy[0] * (line.y2 - line.y1);
		return true;
	}

	/**
	 * Gets the distance and point along a Line2D at a specified y.
	 */
	private static boolean getDistanceAndPointAtY(Line2D.Double line, double y, double[] uxy) {
		double dy = line.y2 - line.y1;
		if (dy == 0)
			return false;
		uxy[0] = (y - line.y1) / dy;
		uxy[1] = line.x1 + uxy[0] * (line.x2 - line.x1);
		uxy[2] = y;
		return true;
	}

	/**
	 * Gets the difference between a pixel and a comparison set of rgb components.
	 *
	 * @return sum of squares of rgb differences
	 */
	private static int getRGBDiffSquared(int pixel, int r, int g, int b) {
		int dr = r - ((pixel >> 16) & 0xff);
		int dg = g - ((pixel >> 8) & 0xff);
		int db = b - (pixel & 0xff);
		return dr * dr + dg * dg + db * db;
	}

	/**
	 * Gets an AlphaComposite object with a specified alpha value.
	 */
	private static AlphaComposite getComposite(int alpha) {
		float a = 1.0f * alpha / 255;
		return AlphaComposite.getInstance(AlphaComposite.SRC_OVER, a);
	}

	/**
	 * Ensures that an image is of a given type, particularly ARGB or RGB.
	 */
	private static BufferedImage ensureType(BufferedImage image, int w, int h, int type) {
		if (image != null && image.getType() == type)
			return image;
		BufferedImage bi = new BufferedImage(w, h, type);
		if (image != null) {
			Graphics2D g = bi.createGraphics();
			g.drawImage(image, 0, 0, null);
			g.dispose();
		}
		return bi;
	}

	private static int[] getPixels(BufferedImage img) {
		return ((DataBufferInt) img.getRaster().getDataBuffer()).getData();
	}

	private static void transferPixels(int[] p0, int x, int y, int w0, int[] p1, int w1, int h1) {
		int srcPos = y * w0 + x;
		int dstPos = 0;
		for (int row = 0; row < h1; row++) {
			System.arraycopy(p0, srcPos, p1, dstPos, w1);
			srcPos += w0;
			dstPos += w1;
		}
	}

	private static BitSet getOpaqueBS(int[] pixels, int w, int h) {
		int nPixels = w * h;
		BitSet bs = new BitSet(nPixels);
		for (int i = nPixels; --i >= 0;) {
			if ((pixels[i] & 0xFF000000) == 0xFF000000)
				bs.set(i);
		}
		return bs;
	}
}
