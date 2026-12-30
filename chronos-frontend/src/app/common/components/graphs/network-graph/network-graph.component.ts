import {
  ChangeDetectionStrategy,
  Component, effect, ElementRef,
  input,
  OnDestroy,
  output,
  ViewChild
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import * as d3 from 'd3';
import { GraphData } from './model/graph-data.model';
import { GraphLink } from './model/graph-link.model';
import { GraphNode } from './model/graph-node.model';
import { defaultNetworkGraphConfig } from './model/network-graph.config';
import { RelationDTO } from 'src/app/common/model/data/response/relation.dto';
import { EntryDTO } from 'src/app/common/model/data/response/entry.dto';


@Component({
  selector: 'chronos-network-graph',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [
    FormsModule
  ],
  templateUrl: './network-graph.component.html',
  styleUrls: ['./network-graph.component.scss'],
})
export class NetworkGraphComponent implements OnDestroy {

  // Inputs
  public readonly graphData = input.required<GraphData>();
  public readonly typeColorMap = input<Record<string, string>>();
  public readonly highlightedElements = input<Array<EntryDTO | RelationDTO>>();

  // Outputs
  public readonly elementClick = output<EntryDTO | RelationDTO>();

  @ViewChild('host',        { static: true }) hostRef!: ElementRef<HTMLDivElement>;
  @ViewChild('svg',         { static: true }) svgRef!:  ElementRef<SVGSVGElement>;
  @ViewChild('zoomLayer',   { static: true }) zoomRef!: ElementRef<SVGGElement>;
  @ViewChild('linksLayer',  { static: true }) linksRef!:ElementRef<SVGGElement>;
  @ViewChild('nodesLayer',  { static: true }) nodesRef!:ElementRef<SVGGElement>;
  @ViewChild('labelsLayer', { static: true }) lblRef!:  ElementRef<SVGGElement>;

  config = defaultNetworkGraphConfig;

  /**
   * Links end at the center of the target node, below the node's circle. This moves the arrowhead (10 units long) back
   * to the circle's edge, including the wider stroke of selected nodes.
   */
  protected readonly arrowRefX = 10 + this.config.nodes.radius + this.config.nodes.strokeWidth;

  private simulation!: d3.Simulation<GraphNode, GraphLink>;
  private resizeObserver!: ResizeObserver;

  // Elements (nodes and links)
  private nodes!: d3.Selection<SVGCircleElement, GraphNode, SVGGElement, unknown>;
  private nodeLabels!: d3.Selection<SVGTextElement, GraphNode, SVGGElement, unknown>;
  
  private links!: d3.Selection<SVGLineElement,   GraphLink, SVGGElement, unknown>;
  private linkLabels!: d3.Selection<SVGTextElement, GraphLink, SVGGElement, unknown>;

  constructor() {
    effect(() => {
      const graphData = this.graphData();
      const typeColorMap = this.typeColorMap();
      if (graphData && typeColorMap) {
        this.buildGraph();
      }
    });
    effect(() => {
      this.update();
    });
  }

  // ─── Lifecycle ────────────────────────────────────────────────────────────

  public ngOnDestroy(): void {
    this.simulation?.stop();
    this.resizeObserver?.disconnect();
  }

  // ─── Graph construction ───────────────────────────────────────────────────

  private buildGraph(): void {
    const hostEl = this.hostRef.nativeElement;
    const w = hostEl.clientWidth;
    const h = hostEl.clientHeight;

    const svg = d3.select(this.svgRef.nativeElement);

    // Zoom behaviour
    if (this.config.zoom.enabled) {
      const zoom = d3.zoom<SVGSVGElement, unknown>()
        .scaleExtent([0.2, 4])
        .on('zoom', (event) => {
          d3.select(this.zoomRef.nativeElement)
            .attr('transform', event.transform);
        });
      svg.call(zoom as any);
    }

    // Deep-copy data so D3 mutations don't corrupt the Angular model
    const nodes: GraphNode[] = this.graphData().nodes.map(n => ({ ...n }));
    const links: GraphLink[] = this.graphData().links.map(l => ({ ...l }));

    // ── Simulation ──────────────────────────────────────────────────────────
    this.simulation?.stop();
    this.simulation = d3.forceSimulation<GraphNode>(nodes)
      .force('link', d3.forceLink<GraphNode, GraphLink>(links)
        .id(d => d.id).distance(120))
      .force('charge', d3.forceManyBody().strength(-400))
      .force('center', d3.forceCenter(w / 2, h / 2))
      .force('collision', d3.forceCollide(this.config.nodes.radius + 10));

    // ── Links ───────────────────────────────────────────────────────────────
    this.links = d3.select(this.linksRef.nativeElement)
      .selectAll<SVGLineElement, GraphLink>('line')
      .data(links, d => d.id)
      .join('line')
      .style('cursor', 'pointer')
      .attr('stroke', this.config.links.color)
      .attr('stroke-width', this.config.links.width)
      .attr('stroke-opacity', this.config.links.opacity)
      .attr('marker-end', 'url(#arrow)')
      .on('click', (_event, d) => {
          const clickedLink = this.graphData().links.find(l => l.id === d.id) ?? null;
          if (clickedLink?._element) {
            this.elementClick.emit(clickedLink._element);
          }
      });

    // Link labels
    this.linkLabels = d3.select(this.linksRef.nativeElement)
      .selectAll<SVGTextElement, GraphLink>('text')
      .data(links, d => d.id)
      .join('text')
      .style('cursor', 'pointer')
      .attr('fill', this.config.links.text.color || this.config.text.color)
      .attr('font-weight', this.config.text.fontWeight)
      .attr('font-size', this.config.links.text.fontSize || this.config.text.fontSize)
      .attr('text-anchor', 'middle')
      .attr('dominant-baseline', 'middle')
      .text(d => d.type)
      .on('click', (_event, d) => {
          const clickedLink = this.graphData().links.find(l => l.id === d.id) ?? null;
          if (clickedLink?._element) {
            this.elementClick.emit(clickedLink._element);
          }
      });

    // ── Nodes ───────────────────────────────────────────────────────────────
    this.nodes = d3.select(this.nodesRef.nativeElement)
      .selectAll<SVGCircleElement, GraphNode>('circle')
      .data(nodes, d => d.id)
      .join('circle')
      .attr('r', this.config.nodes.radius)
      .attr('fill', d => this.nodeColor(d))
      .attr('stroke', this.config.nodes.stroke)
      .attr('stroke-width', this.config.nodes.strokeWidth)
      .style('cursor', 'pointer')
      .call(this.dragBehaviour(this.simulation) as any)
      .on('click', (_event, d) => {
          // Map D3 node back to original Angular model node
          const clickedNode = this.graphData().nodes.find(n => n.id === d.id) ?? null;
          if (clickedNode?._element) {
            this.elementClick.emit(clickedNode?._element);
          }
      });

    // Node labels
    this.nodeLabels = d3.select(this.lblRef.nativeElement)
      .selectAll<SVGTextElement, GraphNode>('text')
      .data(nodes, d => d.id)
      .join('text')
      .attr('text-anchor', 'middle')
      .attr('dominant-baseline', 'middle')
      .attr('fill', this.config.text.color)
      .attr('font-size', this.config.text.fontSize)
      .attr('font-weight', this.config.text.fontWeight)
      .attr('pointer-events', 'none')
      .text(d => this.truncate(d.label, 12))
      .on('click', (_event, d) => {
          // Map D3 node back to original Angular model node
          const clickedNode = this.graphData().nodes.find(n => n.id === d.id) ?? null;
          if (clickedNode?._element) {
            this.elementClick.emit(clickedNode?._element);
          }
      });

    // ── Tick ────────────────────────────────────────────────────────────────
    this.simulation.on('tick', () => {
      this.links
        .attr('x1', d => (d.source as GraphNode).x!)
        .attr('y1', d => (d.source as GraphNode).y!)
        .attr('x2', d => (d.target as GraphNode).x!)
        .attr('y2', d => (d.target as GraphNode).y!);

      this.linkLabels
        .attr('x', d => ((d.source as GraphNode).x! + (d.target as GraphNode).x!) / 2)
        .attr('y', d => ((d.source as GraphNode).y! + (d.target as GraphNode).y!) / 2);

      this.nodes
        .attr('cx', d => d.x!)
        .attr('cy', d => d.y!);

      this.nodeLabels
        .attr('x', d => d.x!)
        .attr('y', d => d.y!);
    });

    // Re-sync label text when Angular model label changes
    // (called from onNodeLabelChange)
    (this as any)._refreshLabels = () => {
      this.nodeLabels.text(d => {
        const updated = this.graphData().nodes.find(n => n.id === d.id);
        return this.truncate(updated?.label ?? d.label, 12);
      });
    };
  }

  // ─── Graph update ───────────────────────────────────────────────────

  private update(): void {
    const modelIds = this.highlightedElements()?.map(el => el.elementId);

    const isSelected = (d: GraphNode | GraphLink) => {
      return d._element?.elementId && modelIds?.includes(d._element?.elementId);
    }

    this.nodes
      .attr('stroke-width', d => isSelected(d) ? this.config.nodes.strokeWidth * 2 : this.config.nodes.strokeWidth)
      .attr('fill', d => this.nodeColor(d, 
        isSelected(d) ? 0.25 : 1
      ));

    this.linkLabels
      .attr('font-weight', d => isSelected(d) ? this.config.text.fontWeight * 2: this.config.text.fontWeight);
      
    this.links
      .attr('stroke-width', d => isSelected(d) ? this.config.links.width * 2: this.config.links.width)
      .attr('stroke-opacity', d => isSelected(d) ? this.config.links.opacity * 2: this.config.links.opacity)
      .attr('marker-end', 'url(#arrow)')

    this.nodeLabels
      .attr('font-weight', d => isSelected(d) ? this.config.text.fontWeight * 2: this.config.text.fontWeight);

  }

  // ─── Drag behaviour ───────────────────────────────────────────────────────

  private dragBehaviour(sim: d3.Simulation<GraphNode, GraphLink>) {
    const drag = d3.drag<SVGCircleElement, GraphNode>();
    if (!this.config.drag.enabled) {
      return drag;
    }
    return drag
        .on('start', (event, d) => {
          if (!event.active) sim.alphaTarget(0.3).restart();
          d.fx = d.x; d.fy = d.y;
        })
        .on('drag', (event, d) => { d.fx = event.x; d.fy = event.y; })
        .on('end',  (event, d) => {
          if (!event.active) sim.alphaTarget(0);
          d.fx = null; d.fy = null;
        });
  }

  // ─── Template helpers ─────────────────────────────────────────────────────

  private nodeColor(node: GraphNode, dimFactor = 1): string {
    var color = this.getTypeColor(node.type);
    var rgbColor = d3.rgb(color).darker(this.config.nodes.dim * dimFactor).formatRgb();
    return rgbColor;
  }

  private truncate(text: string, max: number): string {
    return text.length > max ? text.slice(0, max - 1) + '…' : text;
  }

  private getTypeColor(type: string): string {
    return this.typeColorMap()?.[type] ?? '#a78bfa';
  }
}
