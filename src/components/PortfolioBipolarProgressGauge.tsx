import React from 'react';
import { clampProgressUnits, classifySentimentCode } from '../utils/bipolarGaugeMath';

export interface PortfolioBipolarProgressGaugeProps {
  percentChange: number;
  showScaleLabels?: boolean;
  showThumbBadge?: boolean;
  size?: 'sm' | 'md' | 'lg';
  className?: string;
}

export function resolveBipolarProgress(percentChange: number) {
  const deltaUnits = Math.round(percentChange * 10);
  const progress = clampProgressUnits(deltaUnits);
  const sentiment = classifySentimentCode(Math.round(percentChange * 100));
  const isPositive = sentiment === 1;
  const isNegative = sentiment === -1;

  const accentColor = isPositive ? '#00E676' : isNegative ? '#FF1744' : '#E2E8F0';
  const trackerEmoji = isPositive ? '🚀' : isNegative ? '🚑' : '⚖️';

  return {
    progress,
    percent: progress / 10, // 0 - 100%
    isPositive,
    isNegative,
    accentColor,
    trackerEmoji,
  };
}

export const PortfolioBipolarProgressGauge: React.FC<PortfolioBipolarProgressGaugeProps> = ({
  percentChange,
  showScaleLabels = false,
  showThumbBadge = true,
  size = 'md',
  className = '',
}) => {
  const { progress, percent, isPositive, isNegative, accentColor, trackerEmoji } =
    resolveBipolarProgress(percentChange);

  const trackHeightClass =
    size === 'sm' ? 'h-1.5' : size === 'lg' ? 'h-3.5' : 'h-2.5';
  const thumbSizeClass =
    size === 'sm' ? 'w-5 h-5 text-[10px]' : size === 'lg' ? 'w-7 h-7 text-xs' : 'w-6 h-6 text-[11px]';

  return (
    <div className={`w-full select-none ${className}`}>
      {/* 50%-Origin Bipolar Bar Container */}
      <div className={`relative w-full ${trackHeightClass} bg-neutral-900/90 rounded-full overflow-visible border border-neutral-800/80`}>
        {/* Midpoint 50% Balance Checkpoint (White Vertical Tick) */}
        <div
          className="absolute top-1/2 -translate-y-1/2 left-1/2 w-[2px] h-[calc(100%+4px)] bg-white/90 z-10 shadow-sm pointer-events-none rounded-full"
          title="50% Equilibrium Baseline (100.0)"
        />

        {/* Directional Progress Fill from 50% Origin */}
        {progress >= 500 ? (
          <div
            className="absolute top-0 h-full rounded-r-full transition-all duration-300"
            style={{
              left: '50%',
              width: `${(progress - 500) / 10}%`,
              backgroundColor: '#00E676',
            }}
          />
        ) : (
          <div
            className="absolute top-0 h-full rounded-l-full transition-all duration-300"
            style={{
              left: `${percent}%`,
              width: `${(500 - progress) / 10}%`,
              backgroundColor: '#FF1744',
            }}
          />
        )}

        {/* Dynamic Tracker Thumb Icon Badge Riding on Bar */}
        {showThumbBadge && (
          <div
            className={`absolute top-1/2 ${thumbSizeClass} rounded-full border-2 border-white flex items-center justify-center shadow-lg transition-all duration-300 select-none z-20`}
            style={{
              left: `${percent}%`,
              transform: 'translate(-50%, -50%)',
              backgroundColor: accentColor,
            }}
          >
            <span>{trackerEmoji}</span>
          </div>
        )}
      </div>

      {/* Optional Scale Labels */}
      {showScaleLabels && (
        <div className="flex items-center justify-between text-[9px] font-mono text-neutral-400 mt-2">
          <span>40% (-10%)</span>
          <span className="text-white font-bold">50% Balance (⚖️ 100.0)</span>
          <span>60% (+10%)</span>
        </div>
      )}
    </div>
  );
};
